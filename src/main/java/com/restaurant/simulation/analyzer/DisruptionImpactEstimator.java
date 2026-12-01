package com.restaurant.simulation.analyzer;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.simulation.engine.DurationEstimator;

/** Quantifies delay without selecting a recovery strategy or touching a live service. */
public final class DisruptionImpactEstimator {
    private final DurationEstimator estimator = new DurationEstimator();

    /** Evaluates both forecasts against exactly the supplied immutable snapshot. */
    public DisruptionComparison compare(KitchenSnapshot snapshot, DisruptionScenario scenario) {
        return new DisruptionComparison(estimator.estimate(snapshot), estimator.estimate(snapshot, scenario));
    }
}
