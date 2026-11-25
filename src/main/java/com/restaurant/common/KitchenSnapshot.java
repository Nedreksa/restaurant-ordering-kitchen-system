package com.restaurant.common;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Tüm mutfak istasyonlarının belirli bir andaki salt-okunur ve izole anlık görüntüsü.
 */
public record KitchenSnapshot(
        LocalDateTime capturedAt,
        Map<StationType, StationSnapshot> stations
) {
    public KitchenSnapshot {
        Objects.requireNonNull(capturedAt, "capturedAt null olamaz.");
        stations = Map.copyOf(Objects.requireNonNull(stations, "stations null olamaz."));
    }

    /**
     * Belirtilen istasyonun anlık görüntüsünü döndürür.
     */
    public Optional<StationSnapshot> getStation(StationType stationType) {
        Objects.requireNonNull(stationType, "stationType null olamaz.");
        return Optional.ofNullable(stations.get(stationType));
    }
}
