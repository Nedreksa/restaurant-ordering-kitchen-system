package com.restaurant.common;

import java.util.Objects;

/**
 * Mutfaktaki bir istasyon kesintisini veya yoğunluk artışını tanımlayan değişmez senaryo modeli.
 */
public record DisruptionScenario(
        String scenarioId,
        String name,
        StationType targetStation,
        int outageMinutes,
        double loadMultiplier,
        String description
) {
    public DisruptionScenario {
        if (scenarioId == null || scenarioId.isBlank()) {
            throw new IllegalArgumentException("scenarioId boş olamaz.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name boş olamaz.");
        }
        Objects.requireNonNull(targetStation, "targetStation null olamaz.");
        if (outageMinutes < 0) {
            throw new IllegalArgumentException("outageMinutes negatif olamaz.");
        }
        if (!Double.isFinite(loadMultiplier) || loadMultiplier < 1.0) {
            throw new IllegalArgumentException("loadMultiplier sonlu ve en az 1 olmalıdır.");
        }
        scenarioId = scenarioId.trim();
        name = name.trim();
        description = (description == null) ? "" : description.trim();
    }
}
