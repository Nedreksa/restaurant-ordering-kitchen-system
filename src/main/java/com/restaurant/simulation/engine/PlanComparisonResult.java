package com.restaurant.simulation.engine;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.simulation.analyzer.ImpactReport;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Immutable four-way rehearsal result tied to one snapshot revision and scenario.
 * Negative metric changes favor a plan because changes are calculated as
 * strategy result minus disrupted FIFO.
 */
public record PlanComparisonResult(
        KitchenSnapshot sourceSnapshot,
        DisruptionScenario scenario,
        ImpactReport impactReport,
        DurationEstimate normalFifo,
        DurationEstimate disruptedFifo,
        Map<String, StrategyComparison> strategies
) {
    public PlanComparisonResult {
        Objects.requireNonNull(sourceSnapshot, "sourceSnapshot null olamaz.");
        Objects.requireNonNull(scenario, "scenario null olamaz.");
        Objects.requireNonNull(impactReport, "impactReport null olamaz.");
        Objects.requireNonNull(normalFifo, "normalFifo null olamaz.");
        Objects.requireNonNull(disruptedFifo, "disruptedFifo null olamaz.");
        if (!normalFifo.sourceSnapshot().equals(sourceSnapshot)
                || normalFifo.scenario().isPresent()
                || !disruptedFifo.sourceSnapshot().equals(sourceSnapshot)
                || !disruptedFifo.scenario().filter(scenario::equals).isPresent()
                || !impactReport.snapshotCapturedAt().equals(sourceSnapshot.capturedAt())
                || !impactReport.scenario().equals(scenario)) {
            throw new IllegalArgumentException("Comparison results must be based on the same snapshot and scenario.");
        }
        Map<String, StrategyComparison> sorted = new TreeMap<>(
                Objects.requireNonNull(strategies, "strategies null olamaz."));
        if (sorted.isEmpty()) {
            throw new IllegalArgumentException("At least one Strategy result must be compared.");
        }
        sorted.forEach((name, comparison) -> {
            if (name == null || name.isBlank() || comparison == null
                    || !name.equals(comparison.plan().strategyName())
                    || comparison.plan().sourceRevision() != sourceSnapshot.revision()
                    || !comparison.plan().scenario().equals(scenario)
                    || comparison.plan().approved()) {
                throw new IllegalArgumentException("The Strategy comparison does not match the shared plan contract.");
            }
            validateChanges(comparison, disruptedFifo);
        });
        strategies = Collections.unmodifiableMap(sorted);
    }

    /** Returns whether both wait and table-synchronization metrics improved. */
    public boolean bothPrimaryMetricsImproved(String strategyName) {
        StrategyComparison comparison = requireStrategy(strategyName);
        return comparison.averageWaitChangeMinutes() < 0
                && comparison.maxTableSpreadChangeMinutes() < 0;
    }

    private StrategyComparison requireStrategy(String strategyName) {
        StrategyComparison comparison = strategies.get(Objects.requireNonNull(strategyName, "strategyName null olamaz."));
        if (comparison == null) {
            throw new IllegalArgumentException("Strategy not found in the comparison: " + strategyName);
        }
        return comparison;
    }

    private static void validateChanges(StrategyComparison comparison, DurationEstimate baseline) {
        var plan = comparison.plan();
        if (!plan.waitTimesByOrder().keySet().equals(baseline.waitTimesByOrder().keySet())
                || !plan.waitTimesByTable().keySet().equals(baseline.waitTimesByTable().keySet())) {
            throw new IllegalArgumentException("The Strategy and FIFO under disruption must cover the same orders and tables.");
        }
        for (var entry : plan.waitTimesByOrder().entrySet()) {
            if (comparison.orderWaitChangeMinutes().get(entry.getKey())
                    != Math.subtractExact(entry.getValue(), baseline.waitTimesByOrder().get(entry.getKey()))) {
                throw new IllegalArgumentException("The order wait difference does not match the plan metrics.");
            }
        }
        for (var entry : plan.waitTimesByTable().entrySet()) {
            if (comparison.tableWaitChangeMinutes().get(entry.getKey())
                    != Math.subtractExact(entry.getValue(), baseline.waitTimesByTable().get(entry.getKey()))) {
                throw new IllegalArgumentException("The table wait difference does not match the plan metrics.");
            }
        }
        double expectedAverage = plan.averageWaitMinutes() - baseline.averageWaitMinutes();
        if (Math.abs(comparison.averageWaitChangeMinutes() - expectedAverage) > 1.0e-9
                || comparison.maxTableSpreadChangeMinutes()
                != Math.subtractExact(plan.maxTableSpreadMinutes(), baseline.maxTableSpreadMinutes())
                || comparison.makespanChangeMinutes() != Math.subtractExact(maxWait(plan), baseline.makespanMinutes())) {
            throw new IllegalArgumentException("Aggregate Strategy differences do not match the plan and FIFO metrics.");
        }
    }

    private static int maxWait(com.restaurant.common.RecoveryPlan plan) {
        return plan.waitTimesByOrder().values().stream().mapToInt(Integer::intValue).max().orElse(0);
    }
}
