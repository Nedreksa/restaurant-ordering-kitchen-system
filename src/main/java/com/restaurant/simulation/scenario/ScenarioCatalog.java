package com.restaurant.simulation.scenario;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.StationType;

import java.util.List;
import java.util.Objects;

/** Creates scenarios accepted by the simulation module without changing shared DTOs. */
public final class ScenarioCatalog {
    private ScenarioCatalog() {
    }

    /** Returns immutable demo presets; durations and multipliers are example data. */
    public static List<DisruptionScenario> presets() {
        return List.of(
                create("FRYER-OUTAGE-5", "Fritöz 5 dakika devre dışı", StationType.FRYER,
                        5, 1.0, "Fritözdeki bitmemiş işler kesinti adayıdır."),
                create("GRILL-SLOWDOWN", "Izgara hazırlığı yüzde 50 uzuyor", StationType.GRILL,
                        0, 1.5, "Mevcut ızgara işlerinin kalan hazırlık süresi artar.")
        );
    }

    /** Creates a custom outage, slowdown, combined or no-op scenario. */
    public static DisruptionScenario create(String id, String name, StationType station,
                                            int outageMinutes, double loadMultiplier, String description) {
        DisruptionScenario scenario = new DisruptionScenario(
                id == null ? null : id.trim(), name == null ? null : name.trim(),
                station, outageMinutes, loadMultiplier, description);
        validate(scenario);
        return scenario;
    }

    /**
     * Also validates scenarios constructed directly from the current common DTO.
     * That DTO does not yet reject NaN, infinity or speed-up multipliers.
     */
    public static void validate(DisruptionScenario scenario) {
        Objects.requireNonNull(scenario, "scenario null olamaz.");
        if (!Double.isFinite(scenario.loadMultiplier()) || scenario.loadMultiplier() < 1.0) {
            throw new IllegalArgumentException("Yoğunluk çarpanı sonlu ve en az 1 olmalıdır.");
        }
    }
}
