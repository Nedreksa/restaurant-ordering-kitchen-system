package com.restaurant.kitchen.station;

import com.restaurant.common.ItemStatus;
import com.restaurant.common.KitchenErrorCode;
import com.restaurant.common.KitchenOperationException;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.common.StationSnapshot;
import com.restaurant.common.StationType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Tek bir mutfak istasyonunun canlı durumu: bekleyen kuyruk, eşzamanlı hazırlık
 * kapasitesi, aktif görevler, hazır görevler ve kesinti sayacı.
 *
 * <p>Kurallar (PROJECT_GUIDE bölüm 4):</p>
 * <ul>
 *   <li>Yalnızca çalışan istasyonda, boş kapasite varken ve kuyruğun başındaki görev başlatılabilir.</li>
 *   <li>Görev yalnızca IN_PROGRESS ve kalan süre 0 iken hazır işaretlenir.</li>
 *   <li>Zaman ilerlemesi yalnızca aktif görevlerin kalanını azaltır; bekleyen görevi otomatik başlatmaz.
 *       Kesinti sürerken aktif görevler ilerlemez.</li>
 *   <li>Kesinti sırasında bekleyen görevler DELAYED, kesinti bitince QUEUED olur.</li>
 * </ul>
 *
 * <p>İç listeler dışarı açılmaz; okuma metotları değiştirilemez kopya döndürür.
 * Hata durumunda istasyon değişmeden kalır.</p>
 */
public final class KitchenStation {

    private final StationType stationType;
    private final int capacity;
    private final List<KitchenTask> queue = new ArrayList<>();
    private final List<KitchenTask> active = new ArrayList<>();
    private final List<KitchenTask> ready = new ArrayList<>();
    private int outageRemainingMinutes;

    /**
     * @param stationType istasyon tipi; null olamaz
     * @param capacity    eşzamanlı hazırlanabilecek görev sayısı; en az 1
     */
    public KitchenStation(StationType stationType, int capacity) {
        this.stationType = Objects.requireNonNull(stationType, "stationType null olamaz.");
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity en az 1 olmalıdır.");
        }
        this.capacity = capacity;
    }

    // ---- Değişiklikler ----

    /**
     * Görevi kuyruğun sonuna ekler. İstasyon kesintideyse görev DELAYED olur.
     *
     * @throws IllegalArgumentException görev başka istasyona aitse, başlamışsa veya zaten bu istasyondaysa
     */
    public void enqueue(KitchenTask task) {
        Objects.requireNonNull(task, "task null olamaz.");
        if (task.stationType() != stationType) {
            throw new IllegalArgumentException("Task " + task.taskId() + " belongs to " + task.stationType()
                    + "; it cannot be added to the " + stationType + " queue.");
        }
        if (!task.isPending()) {
            throw new IllegalArgumentException("Only tasks that have not started can be queued: " + task.taskId());
        }
        if (contains(task.taskId())) {
            throw new IllegalArgumentException("Task is already at the station: " + task.taskId());
        }
        if (isOperational()) {
            task.markQueued();
        } else {
            task.markDelayed();
        }
        queue.add(task);
    }

    /**
     * Kuyruğun başındaki görevi hazırlamaya alır.
     *
     * @return başlatılan görev
     * @throws KitchenOperationException UNKNOWN_TASK (istasyonda yok), INVALID_TRANSITION (zaten başlamış),
     *                                   STATION_UNAVAILABLE (kesinti, dolu kapasite veya sıradaki görev değil)
     */
    public KitchenTask startTask(String taskId) {
        KitchenTask task = requireTask(taskId);
        if (!task.isPending()) {
            throw new KitchenOperationException(KitchenErrorCode.INVALID_TRANSITION,
                    "Task " + task.taskId() + " is already " + task.status() + ".");
        }
        if (!isOperational()) {
            throw unavailable(stationType + " station is out of service (" + outageRemainingMinutes + " min left).");
        }
        if (active.size() >= capacity) {
            throw unavailable(stationType + " station is at full capacity (" + capacity + ").");
        }
        if (queue.getFirst() != task) {
            throw unavailable("Task " + task.taskId() + " is not next in line; start "
                    + queue.getFirst().taskId() + " first.");
        }
        queue.removeFirst();
        task.start();
        active.add(task);
        return task;
    }

    /**
     * Hazırlığı biten (kalan süre 0) aktif görevi READY yapar.
     *
     * @param atMinute görevin hazır olduğu mantıksal dakika
     * @return hazır işaretlenen görev
     * @throws KitchenOperationException UNKNOWN_TASK veya INVALID_TRANSITION
     */
    public KitchenTask completeTask(String taskId, int atMinute) {
        if (atMinute < 0) {
            throw new IllegalArgumentException("atMinute negatif olamaz.");
        }
        KitchenTask task = requireTask(taskId);
        if (task.status() != ItemStatus.IN_PROGRESS) {
            throw new KitchenOperationException(KitchenErrorCode.INVALID_TRANSITION,
                    "Task " + task.taskId() + " is " + task.status() + "; only an IN_PROGRESS task can become ready.");
        }
        if (task.remainingMinutes() > 0) {
            throw new KitchenOperationException(KitchenErrorCode.INVALID_TRANSITION,
                    "Task " + task.taskId() + " is not finished yet (" + task.remainingMinutes() + " min left).");
        }
        active.remove(task);
        task.complete(atMinute);
        ready.add(task);
        return task;
    }

    /**
     * Mantıksal zamanı ilerletir. Önce kesinti sayacı düşer; yalnızca kesinti sonrası kalan
     * dakikalar aktif görevlerin süresinden düşülür. Kesinti biterse bekleyen görevler QUEUED olur.
     */
    public void advance(int minutes) {
        if (minutes < 0) {
            throw new IllegalArgumentException("minutes negatif olamaz.");
        }
        int outageSpent = Math.min(outageRemainingMinutes, minutes);
        outageRemainingMinutes -= outageSpent;
        int working = minutes - outageSpent;
        for (KitchenTask task : active) {
            task.progress(working);
        }
        if (isOperational()) {
            queue.forEach(KitchenTask::markQueued);
        }
    }

    /**
     * Şimdiden başlayan bir kesinti uygular. Mevcut kesintiyle toplanmaz; büyük olan alınır.
     * Bekleyen görevler DELAYED olur, aktif görevler IN_PROGRESS kalır ama ilerlemez.
     */
    public void startOutage(int minutes) {
        if (minutes < 0) {
            throw new IllegalArgumentException("minutes negatif olamaz.");
        }
        outageRemainingMinutes = Math.max(outageRemainingMinutes, minutes);
        if (!isOperational()) {
            queue.forEach(KitchenTask::markDelayed);
        }
    }

    /**
     * Teslim veya iptal edilen siparişin tüm görevlerini istasyondan çıkarır.
     *
     * @return çıkarılan görev sayısı
     */
    public int removeOrder(String orderId) {
        Predicate<KitchenTask> ofOrder = task -> task.orderId().equals(orderId);
        int before = taskCount();
        queue.removeIf(ofOrder);
        active.removeIf(ofOrder);
        ready.removeIf(ofOrder);
        return before - taskCount();
    }

    /**
     * Onaylı kurtarma planının bu istasyona düşen kısmını uygular: bekleyen kuyruğu yeni sıraya
     * dizer, verilen görevlerin kalan sürelerini günceller ve gerekiyorsa kesinti başlatır.
     *
     * <p>Önce tüm girdiler doğrulanır, ardından değişiklik yapılır; hata durumunda istasyon
     * değişmez. Aktif görevlerin sırası ve istasyonu korunur. Sıralama ve süre hesabı
     * {@code queue} paketinde yapılır; bu metot yalnızca hazırlanmış sonucu kaydeder.</p>
     *
     * @param queueOrder          bekleyen görev kimlikleri, yeni sırasıyla; mevcut bekleyen kümenin tam permütasyonu
     * @param newRemainingMinutes yeni kalan süreler; yalnızca bu istasyonun bekleyen veya aktif görevleri
     * @param outageMinutes       şimdiden başlayan ek kesinti (mevcut kesintiyle toplanmaz)
     * @throws IllegalArgumentException girdi istasyonun canlı durumuyla tutarsızsa
     */
    public void applyRecovery(List<String> queueOrder, Map<String, Integer> newRemainingMinutes, int outageMinutes) {
        Objects.requireNonNull(queueOrder, "queueOrder null olamaz.");
        Objects.requireNonNull(newRemainingMinutes, "newRemainingMinutes null olamaz.");
        if (outageMinutes < 0) {
            throw new IllegalArgumentException("outageMinutes negatif olamaz.");
        }
        Map<String, KitchenTask> pendingById = new HashMap<>();
        queue.forEach(task -> pendingById.put(task.taskId(), task));
        if (queueOrder.size() != pendingById.size() || !pendingById.keySet().containsAll(queueOrder)
                || new HashSet<>(queueOrder).size() != queueOrder.size()) {
            throw new IllegalArgumentException("The new order for " + stationType + " does not match the waiting tasks exactly.");
        }
        Map<String, KitchenTask> changeable = new HashMap<>(pendingById);
        active.forEach(task -> changeable.put(task.taskId(), task));
        newRemainingMinutes.forEach((id, minutes) -> {
            KitchenTask task = changeable.get(id);
            if (task == null || minutes == null || minutes < 0 || (task.isPending() && minutes == 0)) {
                throw new IllegalArgumentException("Invalid remaining time for " + stationType + ": " + id);
            }
        });

        List<KitchenTask> reordered = queueOrder.stream().map(pendingById::get).toList();
        queue.clear();
        queue.addAll(reordered);
        newRemainingMinutes.forEach((id, minutes) -> changeable.get(id).setRemainingMinutes(minutes));
        startOutage(outageMinutes);
    }

    // ---- Okuma ----

    public StationType stationType() {
        return stationType;
    }

    public int capacity() {
        return capacity;
    }

    public int outageRemainingMinutes() {
        return outageRemainingMinutes;
    }

    public boolean isOperational() {
        return outageRemainingMinutes == 0;
    }

    public boolean contains(String taskId) {
        return findTask(taskId).isPresent();
    }

    public Optional<KitchenTask> findTask(String taskId) {
        if (taskId == null) {
            return Optional.empty();
        }
        String id = taskId.strip();
        return allTasks().stream().filter(task -> task.taskId().equals(id)).findFirst();
    }

    /** Bekleyen görevler, kuyruk sırasıyla (değiştirilemez kopya). */
    public List<KitchenTask> queuedTasks() {
        return List.copyOf(queue);
    }

    /** Hazırlanan görevler, slot sırasıyla (değiştirilemez kopya). */
    public List<KitchenTask> activeTasks() {
        return List.copyOf(active);
    }

    /** Hazır olup siparişi henüz teslim edilmemiş görevler (değiştirilemez kopya). */
    public List<KitchenTask> readyTasks() {
        return List.copyOf(ready);
    }

    public int taskCount() {
        return queue.size() + active.size() + ready.size();
    }

    /** İstasyonun değişmez anlık görüntüsü; canlı görev referansı içermez. */
    public StationSnapshot toSnapshot() {
        return new StationSnapshot(stationType, isOperational(), capacity,
                positioned(queue), positioned(active), outageRemainingMinutes,
                ready.stream().map(task -> task.toSnapshot(0)).toList());
    }

    private static List<KitchenTaskSnapshot> positioned(List<KitchenTask> tasks) {
        List<KitchenTaskSnapshot> result = new ArrayList<>(tasks.size());
        for (int i = 0; i < tasks.size(); i++) {
            result.add(tasks.get(i).toSnapshot(i));
        }
        return result;
    }

    private List<KitchenTask> allTasks() {
        List<KitchenTask> all = new ArrayList<>(taskCount());
        all.addAll(queue);
        all.addAll(active);
        all.addAll(ready);
        return all;
    }

    private KitchenTask requireTask(String taskId) {
        return findTask(taskId).orElseThrow(() -> new KitchenOperationException(KitchenErrorCode.UNKNOWN_TASK,
                "Task not found at station " + stationType + ": " + taskId));
    }

    private static KitchenOperationException unavailable(String message) {
        return new KitchenOperationException(KitchenErrorCode.STATION_UNAVAILABLE, message);
    }
}
