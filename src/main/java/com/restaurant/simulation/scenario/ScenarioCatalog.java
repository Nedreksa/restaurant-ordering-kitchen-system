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
        return examples().stream().map(ScenarioExample::scenario).toList();
    }

    /**
     * Presentation scenarios covering all five stations and three mechanisms:
     * outage, slowdown, and an outage followed by slower preparation.
     * Response guidance is advisory; it does not execute kitchen operations.
     */
    public static List<ScenarioExample> examples() {
        return List.of(
                new ScenarioExample(
                        create("FRYER-OUTAGE-5", "Fryer out of service for 5 minutes", StationType.FRYER,
                                5, 1.0, "Unfinished tasks at the fryer are outage candidates."),
                        "A fryer failure stops preparation of fries and fried items.",
                        "The outage starts immediately; preparation resumes at the same speed after 5 minutes.",
                        "Confirm the outage with the kitchen lead; hold new fryer work and keep the remaining time of active tasks.",
                        "Consider the main dishes going to the same tables as the fried items; compare table synchronization.",
                        "Moving short tasks first can lower the average; it may make long orders wait more."),
                new ScenarioExample(
                        create("GRILL-SLOWDOWN", "Grill team short-staffed", StationType.GRILL,
                                0, 1.5, "The remaining preparation time of current grill tasks grows by 50 percent."),
                        "A smaller grill team slows preparation.",
                        "Staff count is not modelled; a 1.5 multiplier is assumed on the remaining time of current tasks.",
                        "Confirm the team allocation and the new preparation speed; do not treat old estimates as service promises.",
                        "Compare short-job priority with the goal of finishing a table's items close together.",
                        "Speeding up short orders can push long preparations back; staff assignment is not automatic in this system."),
                new ScenarioExample(
                        create("OVEN-OUTAGE-8", "Oven out of service for 8 minutes", StationType.OVEN,
                                8, 1.0, "Oven items are candidates for a temporary outage."),
                        "An oven failure holds back items prepared in the oven.",
                        "The example outage lasts 8 minutes; all oven tasks stay at their own station.",
                        "Confirm the return time with the oven lead; do not move oven tasks to the grill or fryer automatically.",
                        "Consider the other dishes of the tables waiting for an oven item.",
                        "The queue order may change, but this planning does not add equipment capacity."),
                new ScenarioExample(
                        create("COLD-PREP-PAUSE-4", "Cold prep area unavailable for 4 minutes", StationType.COLD_PREP,
                                4, 1.0, "A temporary closure of the prep area holds new tasks."),
                        "The work area being temporarily unavailable holds salads and cold items.",
                        "The area reopens after 4 minutes; permanent ingredient shortage or stock is not modelled.",
                        "Get the time estimate from the person who will reopen the area; hold new preparation at this station.",
                        "Aim to evaluate the ready-time gap between delayed cold items and hot items of the same table.",
                        "Slowing other stations unnecessarily may hold other tables; show the affected tables separately."),
                new ScenarioExample(
                        create("BEVERAGE-SLOWDOWN", "Beverage machine running slowly", StationType.BEVERAGE,
                                0, 2.0, "The remaining preparation time of current beverage tasks doubles."),
                        "Slowdown of the beverage equipment lengthens the beverage queue.",
                        "The machine does not stop; a 2.0 multiplier is assumed on the remaining time of current beverage tasks.",
                        "Confirm that the machine is running and the slowdown rate; tell the service lead which tables wait for drinks.",
                        "Aim to evaluate alternative orders in the beverage queue with short-job and table-integrity goals.",
                        "Focusing only on beverage speed can widen the time gap with the same table's dishes."),
                new ScenarioExample(
                        create("FRYER-RECOVERY", "Fryer reopens but cannot return to its old speed", StationType.FRYER,
                                3, 1.5, "First a 3-minute outage, then a 50 percent time increase on current tasks."),
                        "The fryer reopens after a failure but preparation is still slow.",
                        "A 3-minute outage is assumed first, then a one-time 1.5 multiplier on the remaining preparation times.",
                        "Confirm the reopening; evaluate the new situation without assuming the equipment returned to its old speed.",
                        "Aim to compare the situation with both the closure time and the slow recovery under two planning goals.",
                        "Considering only the outage time can make recovery look faster than it is.")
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
     * Explicit simulation entry check. Shared scenarios also enforce finite,
     * non-speed-up multipliers; null is rejected before any forecast is started.
     */
    public static void validate(DisruptionScenario scenario) {
        Objects.requireNonNull(scenario, "scenario null olamaz.");
        if (!Double.isFinite(scenario.loadMultiplier()) || scenario.loadMultiplier() < 1.0) {
            throw new IllegalArgumentException("The load multiplier must be finite and at least 1.");
        }
    }
}
