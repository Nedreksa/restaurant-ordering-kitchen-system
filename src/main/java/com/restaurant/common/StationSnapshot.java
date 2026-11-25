package com.restaurant.common;

import java.util.List;
import java.util.Objects;

/**
 * Tek bir mutfak istasyonunun kapasite, çalışma durumu ve kuyruklarının salt-okunur kopyası.
 */
public record StationSnapshot(
        StationType stationType,
        boolean operational,
        int capacity,
        List<KitchenTaskSnapshot> queuedTasks,
        List<KitchenTaskSnapshot> activeTasks
) {
    public StationSnapshot {
        Objects.requireNonNull(stationType, "stationType null olamaz.");
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity en az 1 olmalıdır.");
        }
        queuedTasks = List.copyOf(Objects.requireNonNull(queuedTasks, "queuedTasks null olamaz."));
        activeTasks = List.copyOf(Objects.requireNonNull(activeTasks, "activeTasks null olamaz."));
    }
}
