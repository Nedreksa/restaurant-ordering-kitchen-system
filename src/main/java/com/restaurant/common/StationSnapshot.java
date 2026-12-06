package com.restaurant.common;

import java.util.List;
import java.util.Objects;
import java.util.HashSet;
import java.util.Set;

/**
 * Immutable station state with finite remaining downtime and separate task lists.
 * Queue positions and active slot numbers each form a zero-based contiguous set.
 * READY tasks retain their preparation history until the order leaves planning.
 */
public record StationSnapshot(
        StationType stationType,
        boolean operational,
        int capacity,
        List<KitchenTaskSnapshot> queuedTasks,
        List<KitchenTaskSnapshot> activeTasks,
        int outageRemainingMinutes,
        List<KitchenTaskSnapshot> readyTasks
) {
    public StationSnapshot {
        Objects.requireNonNull(stationType, "stationType null olamaz.");
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity en az 1 olmalıdır.");
        }
        queuedTasks = List.copyOf(Objects.requireNonNull(queuedTasks, "queuedTasks null olamaz."));
        activeTasks = List.copyOf(Objects.requireNonNull(activeTasks, "activeTasks null olamaz."));
        readyTasks = List.copyOf(Objects.requireNonNull(readyTasks, "readyTasks null olamaz."));
        if (outageRemainingMinutes < 0 || operational != (outageRemainingMinutes == 0)) {
            throw new IllegalArgumentException("İstasyon çalışma durumu kalan kesinti süresiyle eşleşmelidir.");
        }
        if (activeTasks.size() > capacity) {
            throw new IllegalArgumentException("Aktif görev sayısı istasyon kapasitesini aşamaz.");
        }
        Set<String> ids = new HashSet<>();
        validateTasks(stationType, queuedTasks, Set.of(ItemStatus.QUEUED, ItemStatus.DELAYED), ids, true);
        validateTasks(stationType, activeTasks, Set.of(ItemStatus.IN_PROGRESS), ids, true);
        validateTasks(stationType, readyTasks, Set.of(ItemStatus.READY), ids, false);
    }

    private static void validateTasks(StationType station, List<KitchenTaskSnapshot> tasks,
                                      Set<ItemStatus> allowedStatuses, Set<String> ids, boolean positioned) {
        Set<Integer> positions = new HashSet<>();
        for (KitchenTaskSnapshot task : tasks) {
            if (task.stationType() != station || !allowedStatuses.contains(task.status())) {
                throw new IllegalArgumentException("Görevin istasyonu veya bulunduğu listedeki durumu geçersiz: " + task.taskId());
            }
            if (!ids.add(task.taskId())) {
                throw new IllegalArgumentException("Görev birden fazla listede bulunamaz: " + task.taskId());
            }
            if (positioned && (!positions.add(task.queuePosition()) || task.queuePosition() >= tasks.size())) {
                throw new IllegalArgumentException("Kuyruk/aktif slot konumları 0'dan başlayan kesintisiz bir küme olmalıdır.");
            }
        }
    }
}
