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

/** Prioritizes shorter queued work within each station without moving active tasks. */
public final class LoadBalancingRecoveryStrategy implements RecoveryPlanningStrategy {
    private static final Comparator<KitchenTaskSnapshot> SHORTEST_FIRST = Comparator
            .comparingInt(KitchenTaskSnapshot::remainingMinutes)
            .thenComparingInt(KitchenTaskSnapshot::queuePosition)
            .thenComparing(KitchenTaskSnapshot::taskId);

    private final DurationEstimator estimator;

    public LoadBalancingRecoveryStrategy() {
        this(new DurationEstimator());
    }

    public LoadBalancingRecoveryStrategy(DurationEstimator estimator) {
        this.estimator = Objects.requireNonNull(estimator, "estimator null olamaz.");
    }

    @Override
    public String name() {
        return "Load balancing";
    }

    @Override
    public String purpose() {
        return "Finishes short waiting tasks first at every station to reduce the average order wait.";
    }

    @Override
    public RecoveryPlan plan(KitchenSnapshot snapshot, DisruptionScenario scenario, ImpactReport impact) {
        Objects.requireNonNull(snapshot, "snapshot null olamaz.");
        Objects.requireNonNull(scenario, "scenario null olamaz.");
        Objects.requireNonNull(impact, "impact null olamaz.");
        if (!scenario.equals(impact.scenario())) {
            throw new IllegalArgumentException("The impact report was computed for another scenario.");
        }
        validateImpactMatchesSnapshot(snapshot, impact);

        Map<StationType, List<String>> fifoOrder = orderedQueues(snapshot, false);
        Map<StationType, List<String>> plannedOrder = orderedQueues(snapshot, true);
        DurationEstimate fifo = estimator.estimate(snapshot, scenario, fifoOrder);
        DurationEstimate planned = estimator.estimate(snapshot, scenario, plannedOrder);
        String reason = rationale(fifo, planned);
        RecoveryPlan plan = new RecoveryPlan("recovery-" + UUID.randomUUID(), snapshot.revision(), scenario,
                name(), reason, impact.affectedOrderIds(), plannedTasks(snapshot, plannedOrder, planned),
                planned.waitTimesByOrder(), planned.waitTimesByTable(), planned.averageWaitMinutes(),
                planned.maxTableSpreadMinutes(), false);
        return plan.validateFor(snapshot, scenario, name());
    }

    private static String rationale(DurationEstimate fifo, DurationEstimate planned) {
        double waitChange = fifo.averageWaitMinutes() - planned.averageWaitMinutes();
        int spreadChange = fifo.maxTableSpreadMinutes() - planned.maxTableSpreadMinutes();
        String waitDirection = waitChange > 0 ? "decreased" : waitChange < 0 ? "increased" : "unchanged";
        String spreadDirection = spreadChange > 0 ? "decreased" : spreadChange < 0 ? "increased" : "unchanged";
        return "Compared with FIFO under the disruption, the average open-order finish wait "
                + "went from " + format(fifo.averageWaitMinutes()) + " to " + format(planned.averageWaitMinutes())
                + " minutes (" + waitDirection + "; improvement: " + format(waitChange) + " minutes); "
                + "the largest in-table ready gap went from " + fifo.maxTableSpreadMinutes() + " to "
                + planned.maxTableSpreadMinutes() + " minutes (" + spreadDirection + "; improvement: "
                + spreadChange + " minutes). At each station tasks with the shortest remaining time go first; ties keep the current order "
                + "and taskId. Short-job priority can hurt long jobs or table alignment; "
                + "active tasks and station assignments are kept. The result is an estimate of this ordering rule, "
                + "not a guarantee of the global optimum.";
    }

    private static String format(double value) {
        return String.format(java.util.Locale.ROOT, "%.2f", value);
    }

    private static Map<StationType, List<String>> orderedQueues(KitchenSnapshot snapshot, boolean shortestFirst) {
        Map<StationType, List<String>> result = new EnumMap<>(StationType.class);
        snapshot.stations().forEach((type, station) -> {
            Comparator<KitchenTaskSnapshot> comparator = shortestFirst
                    ? SHORTEST_FIRST
                    : Comparator.comparingInt(KitchenTaskSnapshot::queuePosition)
                    .thenComparing(KitchenTaskSnapshot::taskId);
            result.put(type, station.queuedTasks().stream().sorted(comparator)
                    .map(KitchenTaskSnapshot::taskId).toList());
        });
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
                KitchenTaskSnapshot task = Objects.requireNonNull(queued.get(id), "Task not found in the plan queue.");
                TaskTiming timing = Objects.requireNonNull(timings.get(id), "No estimate found for the task.");
                result.add(new PlannedTaskEntry(id, task.orderId(), task.tableNumber(), station, position,
                        Objects.requireNonNull(timing.startOffsetMinutes()), timing.endOffsetMinutes()));
            }
        });
        return List.copyOf(result);
    }

    private static void validateImpactMatchesSnapshot(KitchenSnapshot snapshot, ImpactReport impact) {
        if (!snapshot.capturedAt().equals(impact.snapshotCapturedAt())) {
            throw new IllegalArgumentException("The impact report was computed for a different snapshot.");
        }
        Map<String, KitchenTaskSnapshot> expected = new HashMap<>();
        snapshot.stations().values().forEach(station -> java.util.stream.Stream
                .of(station.queuedTasks(), station.activeTasks()).flatMap(List::stream)
                .filter(task -> task.remainingMinutes() > 0)
                .forEach(task -> expected.put(task.taskId(), task)));
        Set<String> seen = new HashSet<>();
        java.util.stream.Stream.of(impact.directlyAffectedTasks(), impact.relatedTasks(), impact.unaffectedTasks())
                .flatMap(List::stream).forEach(task -> {
                    if (!seen.add(task.taskId()) || !task.equals(expected.get(task.taskId()))) {
                        throw new IllegalArgumentException("Impact report tasks do not match the snapshot.");
                    }
                });
        if (!seen.equals(expected.keySet())) {
            throw new IllegalArgumentException("The impact report must classify all preparation tasks in the snapshot.");
        }
    }
}
