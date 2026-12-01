package com.restaurant.common;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Immutable kitchen state. revision changes with live operations; simulatedMinute
 * is the explicit logical clock. capturedAt is only a wall-clock display value.
 */
public record KitchenSnapshot(
        LocalDateTime capturedAt,
        Map<StationType, StationSnapshot> stations,
        long revision,
        int simulatedMinute
) {
    public KitchenSnapshot {
        Objects.requireNonNull(capturedAt, "capturedAt null olamaz.");
        stations = Map.copyOf(Objects.requireNonNull(stations, "stations null olamaz."));
        if (revision < 0 || simulatedMinute < 0) {
            throw new IllegalArgumentException("Görüntü sürümü ve mantıksal dakika negatif olamaz.");
        }
        Set<String> ids = new HashSet<>();
        Map<String, Integer> orderTables = new HashMap<>();
        for (var entry : stations.entrySet()) {
            StationSnapshot station = entry.getValue();
            if (entry.getKey() != station.stationType()) {
                throw new IllegalArgumentException("İstasyon anahtarı ile görüntü tipi eşleşmelidir.");
            }
            var tasks = Stream.of(station.queuedTasks(), station.activeTasks(), station.readyTasks())
                    .flatMap(java.util.Collection::stream).toList();
            for (var task : tasks) {
                if (!ids.add(task.taskId())) {
                    throw new IllegalArgumentException("Görüntüde görev kimliği tekrarlanıyor: " + task.taskId());
                }
                Integer table = orderTables.putIfAbsent(task.orderId(), task.tableNumber());
                if (table != null && table != task.tableNumber()) {
                    throw new IllegalArgumentException("Bir sipariş birden fazla masaya ait olamaz: " + task.orderId());
                }
                if (task.readyAtMinute() != null && task.readyAtMinute() > simulatedMinute) {
                    throw new IllegalArgumentException("Hazır olma zamanı görüntünün mantıksal dakikasını aşamaz.");
                }
            }
        }
    }

    /**
     * Belirtilen istasyonun anlık görüntüsünü döndürür.
     */
    public Optional<StationSnapshot> getStation(StationType stationType) {
        Objects.requireNonNull(stationType, "stationType null olamaz.");
        return Optional.ofNullable(stations.get(stationType));
    }
}
