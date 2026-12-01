package com.restaurant.simulation.strategy;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.RecoveryPlan;
import com.restaurant.simulation.analyzer.ImpactReport;

/**
 * A deterministic recovery-planning algorithm that evaluates an immutable kitchen
 * snapshot without reading or changing a live kitchen service.
 *
 * <p>Implementations must use the supplied snapshot and matching impact report,
 * return an unapproved plan, and set its source revision, scenario, and strategy
 * name to the supplied inputs and {@link #name()}. The plan must include a concise
 * human-readable rationale. Invalid or mismatched input should be rejected with
 * {@link IllegalArgumentException}; a strategy must never apply its own result.</p>
 */
public interface RecoveryPlanningStrategy {

    /** Stable display name recorded in the resulting {@link RecoveryPlan}. */
    String name();

    /** Short user-facing statement of the strategy's planning objective. */
    String purpose();

    /**
     * Creates a proposed plan for the supplied snapshot and disruption.
     *
     * @param snapshot immutable kitchen state used as the only planning input
     * @param scenario disruption to evaluate against that state
     * @param impact impact report previously calculated from the same snapshot and scenario
     * @return a structurally valid plan with approved=false
     * @throws IllegalArgumentException if the scenario and impact report do not match
     */
    RecoveryPlan plan(KitchenSnapshot snapshot, DisruptionScenario scenario, ImpactReport impact);
}
