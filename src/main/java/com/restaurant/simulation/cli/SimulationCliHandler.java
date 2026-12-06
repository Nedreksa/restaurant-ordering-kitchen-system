package com.restaurant.simulation.cli;

import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.common.PlannedTaskEntry;
import com.restaurant.common.StationType;
import com.restaurant.simulation.engine.PlanComparisonResult;
import com.restaurant.simulation.engine.RecoverySimulationEngine;
import com.restaurant.simulation.engine.StrategyComparison;
import com.restaurant.simulation.scenario.ScenarioCatalog;
import com.restaurant.simulation.scenario.ScenarioExample;
import com.restaurant.simulation.strategy.LoadBalancingRecoveryStrategy;
import com.restaurant.simulation.strategy.RecoveryPlanningStrategy;
import com.restaurant.simulation.strategy.TableSyncRecoveryStrategy;

import java.io.PrintStream;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Scanner;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Read-only rehearsal menu for comparing disruption and recovery strategies. */
public final class SimulationCliHandler {
    private final Supplier<KitchenSnapshot> snapshots;
    private final RecoverySimulationEngine simulationEngine;
    private final List<ScenarioExample> examples = ScenarioCatalog.examples();

    /** Uses the two shipped recovery strategies for the standalone demo. */
    public SimulationCliHandler(Supplier<KitchenSnapshot> snapshots) {
        this(snapshots, List.of(new TableSyncRecoveryStrategy(), new LoadBalancingRecoveryStrategy()));
    }

    /** Allows callers to supply the strategies available in their application composition. */
    public SimulationCliHandler(Supplier<KitchenSnapshot> snapshots,
                                 List<RecoveryPlanningStrategy> strategies) {
        this(snapshots, new RecoverySimulationEngine(strategies));
    }

    /** Allows dependency injection of a configured simulation engine. */
    public SimulationCliHandler(Supplier<KitchenSnapshot> snapshots,
                                 RecoverySimulationEngine simulationEngine) {
        this.snapshots = Objects.requireNonNull(snapshots, "Snapshot provider must not be null.");
        this.simulationEngine = Objects.requireNonNull(simulationEngine, "simulationEngine null olamaz.");
    }

    /** Runs until 0 or end-of-input. The caller owns and closes both streams. */
    public void run(Scanner input, PrintStream output) {
        Objects.requireNonNull(input, "input null olamaz.");
        Objects.requireNonNull(output, "output null olamaz.");
        while (runOneScenario(input, output).isPresent()) {
            // A manager workflow can instead consume each comparison and decide
            // whether to enter the separate, explicit approval boundary.
        }
    }

    /**
     * Runs the read-only menu until it produces one comparison or the manager
     * exits/ends input. This lets an application compose rehearsal with an
     * approval flow without giving this handler any kitchen write dependency.
     */
    public Optional<PlanComparisonResult> runOneScenario(Scanner input, PrintStream output) {
        Objects.requireNonNull(input, "input null olamaz.");
        Objects.requireNonNull(output, "output null olamaz.");
        while (true) {
            printMenu(output);
            if (!input.hasNextLine()) {
                return Optional.empty();
            }
            int choice;
            try {
                choice = Integer.parseInt(input.nextLine().trim());
            } catch (NumberFormatException invalidInput) {
                output.println("Choose a valid number from the list.");
                continue;
            }
            if (choice == 0) {
                return Optional.empty();
            }
            if (choice < 1 || choice > examples.size()) {
                output.println("Choose a valid number from the list.");
                continue;
            }
            try {
                ScenarioExample example = examples.get(choice - 1);
                KitchenSnapshot snapshot = Objects.requireNonNull(snapshots.get(), "Snapshot provider returned null.");
                PlanComparisonResult result = simulationEngine.compare(snapshot, example.scenario());
                printAnalysis(example, result, output);
                return Optional.of(result);
            } catch (IllegalArgumentException | ArithmeticException | IllegalStateException invalidRehearsal) {
                output.println("Rehearsal could not be created: " + invalidRehearsal.getMessage());
                output.println("This menu never writes to the live kitchen; try again with the current state.");
            }
        }
    }

    private void printMenu(PrintStream output) {
        output.println("\nREHEARSAL AND RECOVERY PLAN COMPARISON");
        for (int i = 0; i < examples.size(); i++) {
            output.println((i + 1) + ") " + examples.get(i).scenario().name());
        }
        output.println("0) Back");
        output.print("Choose a scenario: ");
    }

    private void printAnalysis(ScenarioExample example, PlanComparisonResult result, PrintStream output) {
        var report = result.impactReport();

        output.println("\nSCENARIO: " + result.scenario().name());
        output.println("Problem: " + example.problem());
        output.printf(Locale.ROOT, "Station: %s | Example outage: %d min | Duration multiplier: %.2f%n",
                result.scenario().targetStation(), result.scenario().outageMinutes(), result.scenario().loadMultiplier());
        output.println("Model assumption: " + example.modelAssumption());
        output.println("Snapshot revision: " + result.sourceSnapshot().revision());
        printTasks("Directly affected candidates", report.directlyAffectedTasks(), output);
        printTasks("Other tasks of the same table/order", report.relatedTasks(), output);
        printTasks("Unaffected preparation tasks", report.unaffectedTasks(), output);
        printEstimates(result, output);
        printStrategies(result, output);
        if (report.hasImpact()) {
            output.println("Affected tables: " + report.affectedTableNumbers());
            output.println("Suggested first step: " + example.immediateAction());
            output.println("Recovery goal: " + example.recoveryFocus());
            output.println("Trade-off of the decision: " + example.tradeOff());
        } else {
            output.println("In this snapshot the target station has no preparation task to affect.");
            output.println("Suggested first step: do not touch the live queue; rehearse again if the situation changes.");
        }
        output.println("This rehearsal is read-only; plans are not approved and the live queue is never changed.");
    }

    private void printEstimates(PlanComparisonResult result, PrintStream output) {
        output.println("\nFIFO COMPARISON");
        output.println("Estimates are the remaining completion minutes after the snapshot moment; FIFO order is kept.");
        output.println("Order | Normal FIFO | FIFO under disruption | Extra delay");
        for (String orderId : result.normalFifo().waitTimesByOrder().keySet().stream().sorted().toList()) {
            int normal = result.normalFifo().waitTimesByOrder().get(orderId);
            int disrupted = result.disruptedFifo().waitTimesByOrder().get(orderId);
            output.printf("%s | %d min | %d min | %+d min%n", orderId, normal, disrupted,
                    Math.subtractExact(disrupted, normal));
        }
        output.printf(Locale.ROOT, "Average remaining completion: %.2f -> %.2f min%n",
                result.normalFifo().averageWaitMinutes(), result.disruptedFifo().averageWaitMinutes());
        output.printf("Largest in-table ready gap: %d -> %d min%n",
                result.normalFifo().maxTableSpreadMinutes(), result.disruptedFifo().maxTableSpreadMinutes());
        output.printf("Last task finish: %d -> %d min%n",
                result.normalFifo().makespanMinutes(), result.disruptedFifo().makespanMinutes());
        output.println("Estimate; assumes the next preparation starts as soon as ready tasks are picked up.");
    }

    private void printStrategies(PlanComparisonResult result, PrintStream output) {
        output.println("\nRECOVERY STRATEGIES (every difference is relative to FIFO under the disruption)");
        int index = 1;
        for (Map.Entry<String, StrategyComparison> entry : result.strategies().entrySet()) {
            StrategyComparison comparison = entry.getValue();
            output.printf(Locale.ROOT,
                    "%d) %s | average wait %+.2f min | table gap %+d min | last finish %+d min%n",
                    index++, entry.getKey(), comparison.averageWaitChangeMinutes(),
                    comparison.maxTableSpreadChangeMinutes(), comparison.makespanChangeMinutes());
            output.println("   Reason: " + comparison.plan().recommendationReason());
            output.println("   Order differences (strategy - FIFO): " + comparison.orderWaitChangeMinutes());
            output.println("   Table differences (strategy - FIFO): " + comparison.tableWaitChangeMinutes());
            printQueueChanges(result.sourceSnapshot(), comparison, output);
        }
        output.println("A negative difference means the metric decreased, a positive one that it increased.");
        output.println("Average wait and table synchronization are different goals; there is no single automatic winner.");
    }

    private void printQueueChanges(KitchenSnapshot snapshot, StrategyComparison comparison, PrintStream output) {
        Map<StationType, List<PlannedTaskEntry>> plannedByStation = comparison.plan().plannedTasks().stream()
                .collect(Collectors.groupingBy(PlannedTaskEntry::stationType, TreeMap::new,
                        Collectors.collectingAndThen(Collectors.toList(), tasks -> tasks.stream()
                                .sorted(Comparator.comparingInt(PlannedTaskEntry::newQueuePosition)).toList())));
        for (StationType station : StationType.values()) {
            List<PlannedTaskEntry> planned = plannedByStation.getOrDefault(station, List.of());
            if (planned.isEmpty()) {
                continue;
            }
            List<String> original = snapshot.stations().get(station).queuedTasks().stream()
                    .map(KitchenTaskSnapshot::taskId).toList();
            List<String> reordered = planned.stream().map(PlannedTaskEntry::taskId).toList();
            output.printf("   %s queue: %s -> %s%n", station, original, reordered);
        }
    }

    private void printTasks(String label, List<KitchenTaskSnapshot> tasks, PrintStream output) {
        output.println(label + " (" + tasks.size() + "):");
        for (KitchenTaskSnapshot task : tasks) {
            output.printf("  %s | Table %d | %s | %s | %s%n",
                    task.taskId(), task.tableNumber(), task.itemName(), task.stationType(), task.status());
        }
    }
}
