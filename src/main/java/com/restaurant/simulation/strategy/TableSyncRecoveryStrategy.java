package com.restaurant.simulation.strategy;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.common.PlannedTaskEntry;
import com.restaurant.common.RecoveryPlan;
import com.restaurant.common.StationType;
import com.restaurant.simulation.analyzer.ImpactReport;
import com.restaurant.simulation.engine.DurationEstimate;
import com.restaurant.simulation.engine.DurationEstimator;
import com.restaurant.simulation.engine.TaskTiming;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Improves cross-station readiness alignment using deterministic adjacent queue swaps. */
public final class TableSyncRecoveryStrategy implements RecoveryPlanningStrategy {
    private static final int MAX_IMPROVEMENT_ROUNDS = 50;
    private static final Comparator<KitchenTaskSnapshot> FIFO_ORDER = Comparator
            .comparingInt(KitchenTaskSnapshot::queuePosition).thenComparing(KitchenTaskSnapshot::taskId);

    private final DurationEstimator estimator;

    public TableSyncRecoveryStrategy() {
        this(new DurationEstimator());
    }

    public TableSyncRecoveryStrategy(DurationEstimator estimator) {
        this.estimator = Objects.requireNonNull(estimator, "estimator null olamaz.");
    }

    @Override
    public String name() {
        return "Table synchronization";
    }

    @Override
    public String purpose() {
        return "Brings the ready times of items at the same table closer together.";
    }

    @Override
    public RecoveryPlan plan(KitchenSnapshot snapshot, DisruptionScenario scenario, ImpactReport impact) {
        Objects.requireNonNull(snapshot, "snapshot null olamaz.");
        Objects.requireNonNull(scenario, "scenario null olamaz.");
        Objects.requireNonNull(impact, "impact null olamaz.");
        if (!scenario.equals(impact.scenario())) {
            throw new IllegalArgumentException("The impact report was computed for another scenario.");
        }
        validateImpactBelongsToSnapshot(snapshot, impact);

        Map<StationType, List<String>> order = fifoOrder(snapshot);
        DurationEstimate fifo = estimator.estimate(snapshot, scenario, order);
        DurationEstimate current = fifo;
        for (int round = 0; round < MAX_IMPROVEMENT_ROUNDS; round++) {
            Map<StationType, List<String>> bestOrder = null;
            DurationEstimate bestEstimate = current;
            for (StationType station : StationType.values()) {
                List<String> queue = order.get(station);
                if (queue == null) continue;
                for (int index = 0; index + 1 < queue.size(); index++) {
                    Map<StationType, List<String>> candidate = swapped(order, station, index);
                    DurationEstimate estimate = estimator.estimate(snapshot, scenario, candidate);
                    if (compare(estimate, bestEstimate) < 0) {
                        bestOrder = candidate;
                        bestEstimate = estimate;
                    }
                }
            }
            if (bestOrder == null) break;
            order = bestOrder;
            current = bestEstimate;
        }

        int spreadImprovement = fifo.maxTableSpreadMinutes() - current.maxTableSpreadMinutes();
        String reason = "Under the disruption, the largest in-table ready gap with FIFO went from "
                + fifo.maxTableSpreadMinutes() + " to " + current.maxTableSpreadMinutes()
                + " minutes (improvement: " + spreadImprovement + " minutes); the average order wait is "
                + format(current.averageWaitMinutes()) + " minutes. Only adjacent waiting tasks were reordered; "
                + "active tasks and station assignments are kept. Local search does not guarantee a global optimum.";
        List<PlannedTaskEntry> tasks = plannedTasks(snapshot, order, current);
        RecoveryPlan plan = new RecoveryPlan("recovery-" + UUID.randomUUID(), snapshot.revision(), scenario,
                name(), reason, impact.affectedOrderIds(), tasks, current.waitTimesByOrder(),
                current.waitTimesByTable(), current.averageWaitMinutes(), current.maxTableSpreadMinutes(), false);
        return plan.validateFor(snapshot, scenario, name());
    }

    private static int compare(DurationEstimate left, DurationEstimate right) {
        int spread = Integer.compare(left.maxTableSpreadMinutes(), right.maxTableSpreadMinutes());
        if (spread != 0) return spread;
        int average = Double.compare(left.averageWaitMinutes(), right.averageWaitMinutes());
        if (average != 0) return average;
        return Integer.compare(left.makespanMinutes(), right.makespanMinutes());
    }

    private static String format(double value) {
        return String.format(java.util.Locale.ROOT, "%.2f", value);
    }

    private static Map<StationType, List<String>> fifoOrder(KitchenSnapshot snapshot) {
        Map<StationType, List<String>> result = new EnumMap<>(StationType.class);
        snapshot.stations().forEach((type, station) -> result.put(type, station.queuedTasks().stream()
                .sorted(FIFO_ORDER).map(KitchenTaskSnapshot::taskId).toList()));
        return result;
    }

    private static Map<StationType, List<String>> swapped(Map<StationType, List<String>> source,
                                                           StationType station, int index) {
        Map<StationType, List<String>> result = new EnumMap<>(StationType.class);
        source.forEach((type, ids) -> result.put(type, new ArrayList<>(ids)));
        List<String> queue = result.get(station);
        java.util.Collections.swap(queue, index, index + 1);
        result.replaceAll((ignored, ids) -> List.copyOf(ids));
        return result;
    }

    private static List<PlannedTaskEntry> plannedTasks(KitchenSnapshot snapshot,
                                                       Map<StationType, List<String>> order,
                                                       DurationEstimate estimate) {
        Map<String, KitchenTaskSnapshot> queued = new HashMap<>();
        snapshot.stations().values().forEach(station -> station.queuedTasks()
                .forEach(task -> queued.put(task.taskId(), task)));
        Map<String, TaskTiming> timings = new HashMap<>();
        estimate.tasks().forEach(timing -> timings.put(timing.task().taskId(), timing));
        List<PlannedTaskEntry> result = new ArrayList<>();
        order.forEach((station, ids) -> {
            for (int position = 0; position < ids.size(); position++) {
                String id = ids.get(position);
                KitchenTaskSnapshot task = queued.get(id);
                TaskTiming timing = timings.get(id);
                result.add(new PlannedTaskEntry(id, task.orderId(), task.tableNumber(), station, position,
                        Objects.requireNonNull(timing.startOffsetMinutes()), timing.endOffsetMinutes()));
            }
        });
        return List.copyOf(result);
    }

    private static void validateImpactBelongsToSnapshot(KitchenSnapshot snapshot, ImpactReport impact) {
        Map<String, KitchenTaskSnapshot> source = new HashMap<>();
        snapshot.stations().values().forEach(station -> java.util.stream.Stream.of(station.queuedTasks(),
                station.activeTasks(), station.readyTasks()).flatMap(List::stream)
                .forEach(task -> source.put(task.taskId(), task)));
        Set<String> seen = new HashSet<>();
        java.util.stream.Stream.of(impact.directlyAffectedTasks(), impact.relatedTasks(), impact.unaffectedTasks())
                .flatMap(List::stream).forEach(task -> {
                    if (!seen.add(task.taskId()) || !task.equals(source.get(task.taskId()))) {
                        throw new IllegalArgumentException("The impact report does not match the tasks in the snapshot.");
                    }
                });
    }
}
