package com.restaurant.kitchen.service;

import com.restaurant.common.KitchenErrorCode;
import com.restaurant.common.KitchenOperationException;
import com.restaurant.common.KitchenService;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.Order;
import com.restaurant.common.OrderStatus;
import com.restaurant.common.RecoveryPlan;
import com.restaurant.common.StationSnapshot;
import com.restaurant.common.StationType;
import com.restaurant.kitchen.queue.RecoveryPlanApplier;
import com.restaurant.kitchen.queue.RecoveryReport;
import com.restaurant.kitchen.station.KitchenStation;
import com.restaurant.kitchen.station.KitchenTask;
import com.restaurant.kitchen.station.StationRouter;
import com.restaurant.kitchen.state.ManagedOrder;
import com.restaurant.kitchen.state.OrderTransition;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Canlı mutfağın tek doğruluk kaynağı ve {@link KitchenService} sözleşmesinin gerçek uygulaması.
 *
 * <p>Sipariş durumlarını {@link ManagedOrder} (State kalıbı), istasyon kuyruklarını
 * {@link StationRouter} üzerinden yönetir. Dışarıya yalnızca değişmez
 * {@link KitchenSnapshot} kopyası verilir; canlı görev veya liste referansı sızmaz.</p>
 *
 * <p>Her başarılı canlı değişiklik {@link #revision()} değerini bir artırır; snapshot almak
 * artırmaz. Zaman yalnızca {@link #advanceMinutes(int)} ile ilerler. Reddedilen bir işlem
 * {@link KitchenOperationException} fırlatır ve canlı durumu, revision'ı ve geçmişi değiştirmez.</p>
 */
public final class KitchenFacade implements KitchenService {

    private final StationRouter router;
    private final Map<String, ManagedOrder> orders = new LinkedHashMap<>();
    private final RecoveryPlanApplier planApplier = new RecoveryPlanApplier();
    private final Set<String> appliedPlanIds = new HashSet<>();
    private RecoveryReport lastRecoveryReport;
    private long revision;
    private int simulatedMinute;

    /** Tüm istasyon tiplerini kapasite 1 ile açan mutfak. */
    public KitchenFacade() {
        this(StationRouter.withAllStations());
    }

    /**
     * @param capacities açılacak istasyonlar ve kapasiteleri
     */
    public KitchenFacade(Map<StationType, Integer> capacities) {
        this(new StationRouter(capacities));
    }

    private KitchenFacade(StationRouter router) {
        this.router = router;
    }

    // ---- KitchenService ----

    /**
     * Siparişi PLACED durumunda kaydeder ve kalemlerini istasyon kuyruklarına dağıtır.
     *
     * @throws KitchenOperationException DUPLICATE_ORDER aynı orderId daha önce gönderildiyse,
     *                                   STATION_UNAVAILABLE kalemin istasyonu mutfakta yoksa
     */
    @Override
    public void submitOrder(Order order) {
        Objects.requireNonNull(order, "order null olamaz.");
        if (orders.containsKey(order.orderId())) {
            throw new KitchenOperationException(KitchenErrorCode.DUPLICATE_ORDER,
                    "Order " + order.orderId() + " is already in the kitchen; it cannot be accepted twice.");
        }
        ManagedOrder managed = new ManagedOrder(order, () -> simulatedMinute);
        router.route(order);
        orders.put(order.orderId(), managed);
        revision++;
    }

    @Override
    public Optional<OrderStatus> getOrderStatus(String orderId) {
        return findOrder(orderId).map(ManagedOrder::status);
    }

    /**
     * Tüm istasyonların değişmez kopyasını mevcut revision ve mantıksal dakikayla döndürür.
     * Teslim veya iptal edilen siparişlerin görevleri bu görüntüde yer almaz.
     */
    @Override
    public KitchenSnapshot createSnapshot() {
        Map<StationType, StationSnapshot> stations = new EnumMap<>(StationType.class);
        router.stations().forEach((type, station) -> stations.put(type, station.toSnapshot()));
        return new KitchenSnapshot(LocalDateTime.now(), stations, revision, simulatedMinute);
    }

    /**
     * Onaylı kurtarma planını canlı mutfağa tek işlemde uygular: seçilen senaryo (kesinti ve
     * süre çarpanı) ile yeni bekleyen sırası birlikte kaydedilir. Aktif ve hazır görevler korunur.
     *
     * <p>Kontrol sırası: onay, aynı planın tekrarı, revision, planın canlı mutfakla tutarlılığı.
     * Herhangi bir hata canlı durumu, revision'ı ve uygulanmış plan kaydını değiştirmez.</p>
     *
     * @throws KitchenOperationException PLAN_NOT_APPROVED, PLAN_ALREADY_APPLIED, STALE_PLAN veya INVALID_PLAN
     */
    @Override
    public void applyRecoveryPlan(RecoveryPlan plan) {
        Objects.requireNonNull(plan, "plan null olamaz.");
        if (!plan.approved()) {
            throw new KitchenOperationException(KitchenErrorCode.PLAN_NOT_APPROVED,
                    "Plan " + plan.planId() + " has no manager approval; not applied.");
        }
        if (appliedPlanIds.contains(plan.planId())) {
            throw new KitchenOperationException(KitchenErrorCode.PLAN_ALREADY_APPLIED,
                    "Plan " + plan.planId() + " was already applied; it cannot be applied twice.");
        }
        if (plan.sourceRevision() != revision) {
            throw new KitchenOperationException(KitchenErrorCode.STALE_PLAN,
                    "Plan " + plan.planId() + " was computed for revision " + plan.sourceRevision()
                            + ", the kitchen is now at revision " + revision
                            + ". Run the rehearsal again.");
        }
        RecoveryReport report = planApplier.apply(plan, router);
        appliedPlanIds.add(plan.planId());
        lastRecoveryReport = report;
        revision++;
    }

    /** Son başarıyla uygulanan kurtarma planının özeti; henüz plan uygulanmadıysa boş. */
    public Optional<RecoveryReport> lastRecoveryReport() {
        return Optional.ofNullable(lastRecoveryReport);
    }

    // ---- Mutfak operasyonları (Command kalıbının receiver yüzeyi) ----

    /**
     * İstasyondaki sıradaki görevi hazırlamaya alır; siparişin ilk görevi ise sipariş PREPARING olur.
     *
     * @throws KitchenOperationException UNKNOWN_TASK, INVALID_TRANSITION veya STATION_UNAVAILABLE
     */
    public void startTask(String taskId) {
        KitchenStation station = requireStationOf(taskId);
        KitchenTask task = station.findTask(taskId).orElseThrow();
        ManagedOrder order = orders.get(task.orderId());
        requireActiveOrder(order);
        station.startTask(task.taskId());
        order.itemStarted(task.taskId());
        revision++;
    }

    /**
     * Hazırlığı biten görevi READY yapar; siparişin son görevi ise sipariş otomatik READY olur.
     *
     * @throws KitchenOperationException UNKNOWN_TASK veya INVALID_TRANSITION
     */
    public void completeTask(String taskId) {
        KitchenStation station = requireStationOf(taskId);
        KitchenTask task = station.findTask(taskId).orElseThrow();
        ManagedOrder order = orders.get(task.orderId());
        requireActiveOrder(order);
        station.completeTask(task.taskId(), simulatedMinute);
        order.itemReady(task.taskId());
        revision++;
    }

    /**
     * READY siparişi teslim eder ve görevlerini mutfaktan çıkarır.
     *
     * @throws KitchenOperationException UNKNOWN_ORDER veya INVALID_TRANSITION (sipariş READY değil)
     */
    public void deliverOrder(String orderId) {
        ManagedOrder order = requireOrder(orderId);
        order.deliver();
        router.removeOrder(order.orderId());
        revision++;
    }

    /**
     * Hiçbir görevi başlamamış siparişi iptal eder ve görevlerini kuyruklardan çıkarır.
     *
     * @throws KitchenOperationException UNKNOWN_ORDER veya INVALID_TRANSITION
     */
    public void cancelOrder(String orderId) {
        ManagedOrder order = requireOrder(orderId);
        order.cancel();
        router.removeOrder(order.orderId());
        revision++;
    }

    /**
     * Mantıksal zamanı ilerletir: kesinti sayaçları düşer, aktif görevler ilerler.
     * Bekleyen görevler otomatik başlamaz.
     *
     * @param minutes en az 1
     */
    public void advanceMinutes(int minutes) {
        if (minutes < 1) {
            throw new IllegalArgumentException("Time must advance by at least 1 minute.");
        }
        int next = Math.addExact(simulatedMinute, minutes);
        router.stations().values().forEach(station -> station.advance(minutes));
        simulatedMinute = next;
        revision++;
    }

    // ---- Okuma ----

    /** Her başarılı canlı değişiklikte artan sürüm numarası. */
    public long revision() {
        return revision;
    }

    /** Demo başlangıcından bu yana geçen mantıksal dakika. */
    public int simulatedMinute() {
        return simulatedMinute;
    }

    /** Siparişin başarılı durum geçişleri, zaman sırasıyla (değiştirilemez). */
    public List<OrderTransition> orderHistory(String orderId) {
        return requireOrder(orderId).history();
    }

    /** Mutfaktaki tüm siparişlerin güncel durumu, kabul sırasıyla (değiştirilemez). */
    public Map<String, OrderStatus> orderStatuses() {
        Map<String, OrderStatus> result = new LinkedHashMap<>();
        orders.forEach((id, order) -> result.put(id, order.status()));
        return Collections.unmodifiableMap(result);
    }

    // ---- yardımcılar ----

    private Optional<ManagedOrder> findOrder(String orderId) {
        if (orderId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(orders.get(orderId.strip()));
    }

    private ManagedOrder requireOrder(String orderId) {
        return findOrder(orderId).orElseThrow(() -> new KitchenOperationException(
                KitchenErrorCode.UNKNOWN_ORDER, "Order not found: " + orderId));
    }

    private KitchenStation requireStationOf(String taskId) {
        return router.stationOf(taskId).orElseThrow(() -> new KitchenOperationException(
                KitchenErrorCode.UNKNOWN_TASK, "Task not found: " + taskId));
    }

    private static void requireActiveOrder(ManagedOrder order) {
        if (order.isTerminal()) {
            throw new KitchenOperationException(KitchenErrorCode.INVALID_TRANSITION,
                    "Order " + order.orderId() + " is " + order.status() + "; the task cannot be processed.");
        }
    }
}
