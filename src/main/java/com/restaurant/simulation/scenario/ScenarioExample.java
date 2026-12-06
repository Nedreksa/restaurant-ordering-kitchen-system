package com.restaurant.simulation.scenario;

import com.restaurant.common.DisruptionScenario;

/** An incident with an explicit modeling assumption and human response guidance. */
public record ScenarioExample(
        DisruptionScenario scenario,
        String problem,
        String modelAssumption,
        String immediateAction,
        String recoveryFocus,
        String tradeOff
) {
    public ScenarioExample {
        ScenarioCatalog.validate(scenario);
        problem = required(problem);
        modelAssumption = required(modelAssumption);
        immediateAction = required(immediateAction);
        recoveryFocus = required(recoveryFocus);
        tradeOff = required(tradeOff);
    }

    private static String required(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Scenario description and response fields must not be blank.");
        }
        return text.trim();
    }
}
