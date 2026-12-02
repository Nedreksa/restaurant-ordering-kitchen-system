package com.restaurant.simulation.engine;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.common.PlannedTaskEntry;
import com.restaurant.common.RecoveryPlan;
import com.restaurant.common.StationSnapshot;
import com.restaurant.common.StationType;
import com.restaurant.simulation.analyzer.ImpactAnalyzer;
import com.restaurant.simulation.analyzer.ImpactReport;
import com.restaurant.simulation.strategy.RecoveryPlanningStrategy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * Orchestrates isolated forecasts and validates every strategy result before
 * exposing a comparison. It never reads or mutates a live KitchenService.
 */
public final class RecoverySimulationEngine {
    private static final double METRIC_TOLERANCE = 1.0e-9;

    private final ImpactAnalyzer impactAnalyzer;
    private final DurationEstimator durationEstimator;
    private final List<RecoveryPlanningStrategy> strategies;

    public RecoverySimulationEngine(List<RecoveryPlanningStrategy> strategies) {
        this(new ImpactAnalyzer(), new DurationEstimator(), strategies);
    }

    public RecoverySimulationEngine(ImpactAnalyzer impactAnalyzer, DurationEstimator durationEstimator,
                                    List<RecoveryPlanningStrategy> strategies) {
        this.impactAnalyzer = Objects.requireNonNull(impactAnalyzer, "impactAnalyzer null olamaz.");
        this.durationEstimator = Objects.requireNonNull(durationEstimator, "durationEstimator null olamaz.");
        Objects.requireNonNull(strategies, "strategies null olamaz.");
        if (strategies.isEmpty()) {
            throw new IllegalArgumentException("En az bir recovery Strategy kaydedilmelidir.");
        }
        List<RecoveryPlanningStrategy> copy = List.copyOf(strategies);
        Set<String> names = new HashSet<>();
        for (RecoveryPlanningStrategy strategy : copy) {
            Objects.requireNonNull(strategy, "Strategy null olamaz.");
            String name = requiredText(strategy.name(), "Strategy name");
            requiredText(strategy.purpose(), "Strategy purpose");
            if (!names.add(name)) {
                throw new IllegalArgumentException("Strategy adları karşılaştırma içinde benzersiz olmalıdır: " + name);
            }
        }
        this.strategies = copy;
    }

    /**
     * Calculates normal FIFO, disrupted FIFO and one unapproved plan per strategy
     * from the exact same immutable inputs.
     *
     * @throws IllegalArgumentException for invalid inputs or an inconsistent strategy result
     */
    public PlanComparisonResult compare(KitchenSnapshot snapshot, DisruptionScenario scenario) {
        Objects.requireNonNull(snapshot, "snapshot null olamaz.");
        Objects.requireNonNull(scenario, "scenario null olamaz.");
        ImpactReport impact = impactAnalyzer.analyze(snapshot, scenario);
        DurationEstimate normalFifo = durationEstimator.estimate(snapshot);
        DurationEstimate disruptedFifo = durationEstimator.estimate(snapshot, scenario);
        Map<String, StrategyComparison> comparisons = new TreeMap<>();

        for (RecoveryPlanningStrategy strategy : strategies) {
            String expectedName = requiredText(strategy.name(), "Strategy name");
            String expectedPurpose = requiredText(strategy.purpose(), "Strategy purpose");
            RecoveryPlan plan = Objects.requireNonNull(strategy.plan(snapshot, scenario, impact),
                    "Strategy null plan döndü: " + expectedName);
            if (!expectedName.equals(strategy.name()) || !expectedPurpose.equals(strategy.purpose())) {
                throw new IllegalArgumentException("Strategy adı veya amacı çalışma sırasında değişti: " + expectedName);
            }
            plan.validateFor(snapshot, scenario, expectedName);
            DurationEstimate planned = validateAndEstimatePlan(snapshot, scenario, impact, plan, expectedName);
            comparisons.put(expectedName, comparison(plan, disruptedFifo, planned));
        }
        return new PlanComparisonResult(snapshot, scenario, impact, normalFifo, disruptedFifo, comparisons);
    }

    private DurationEstimate validateAndEstimatePlan(KitchenSnapshot snapshot, DisruptionScenario scenario,
                                                     ImpactReport impact, RecoveryPlan plan, String strategyName) {
        Map<String, KitchenTaskSnapshot> queued = new HashMap<>();
        snapshot.stations().values().forEach(station -> station.queuedTasks()
                .forEach(task -> queued.put(task.taskId(), task)));
        Map<StationType, List<PlannedTaskEntry>> byStation = new EnumMap<>(StationType.class);
        Set<String> taskIds = new HashSet<>();
        for (PlannedTaskEntry entry : plan.plannedTasks()) {
            if (!taskIds.add(entry.taskId())) {
                throw invalidPlan(strategyName, "görev kimliği tekrarlanıyor: " + entry.taskId());
            }
            KitchenTaskSnapshot original = queued.get(entry.taskId());
            if (original == null || original.stationType() != entry.stationType()
                    || !original.orderId().equals(entry.orderId())
                    || original.tableNumber() != entry.tableNumber()) {
                throw invalidPlan(strategyName, "görev kimliği, siparişi, masası veya istasyonu snapshot ile uyuşmuyor: "
                        + entry.taskId());
            }
            byStation.computeIfAbsent(entry.stationType(), ignored -> new ArrayList<>()).add(entry);
        }
        if (!taskIds.equals(queued.keySet())) {
            Set<String> missing = new HashSet<>(queued.keySet());
            missing.removeAll(taskIds);
            throw invalidPlan(strategyName, "bekleyen görev kümesi eksik veya fazla: " + missing);
        }

        Map<StationType, List<String>> queueOrder = new EnumMap<>(StationType.class);
        for (StationSnapshot station : snapshot.stations().values()) {
            List<PlannedTaskEntry> entries = byStation.getOrDefault(station.stationType(), List.of()).stream()
                    .sorted(java.util.Comparator.comparingInt(PlannedTaskEntry::newQueuePosition)).toList();
            List<String> ids = new ArrayList<>(entries.size());
            for (int index = 0; index < entries.size(); index++) {
                PlannedTaskEntry entry = entries.get(index);
                if (entry.newQueuePosition() != index) {
                    throw invalidPlan(strategyName, "istasyon sırası 0'dan kesintisiz değil: " + station.stationType());
                }
                ids.add(entry.taskId());
            }
            queueOrder.put(station.stationType(), List.copyOf(ids));
        }
        if (!plan.affectedOrderIds().equals(impact.affectedOrderIds())) {
            throw invalidPlan(strategyName, "etkilenen sipariş listesi ImpactReport ile eşleşmiyor.");
        }

        DurationEstimate estimate = durationEstimator.estimate(snapshot, scenario, queueOrder);
        Map<String, TaskTiming> predictedTimings = new HashMap<>();
        estimate.tasks().forEach(timing -> predictedTimings.put(timing.task().taskId(), timing));
        for (PlannedTaskEntry entry : plan.plannedTasks()) {
            TaskTiming timing = predictedTimings.get(entry.taskId());
            if (timing == null || timing.startOffsetMinutes() == null
                    || timing.startOffsetMinutes() != entry.estimatedStartMinute()
                    || timing.endOffsetMinutes() != entry.estimatedEndMinute()) {
                throw invalidPlan(strategyName, "görev tahmini ortak DurationEstimator ile uyuşmuyor: " + entry.taskId());
            }
        }
        if (!plan.waitTimesByOrder().equals(estimate.waitTimesByOrder())
                || !plan.waitTimesByTable().equals(estimate.waitTimesByTable())
                || plan.maxTableSpreadMinutes() != estimate.maxTableSpreadMinutes()
                || Math.abs(plan.averageWaitMinutes() - estimate.averageWaitMinutes()) > METRIC_TOLERANCE) {
            throw invalidPlan(strategyName, "plan metrikleri ortak DurationEstimator ile uyuşmuyor.");
        }
        return estimate;
    }

    private static StrategyComparison comparison(RecoveryPlan plan, DurationEstimate disruptedFifo,
                                                  DurationEstimate planned) {
        Map<String, Integer> orderChanges = subtract(planned.waitTimesByOrder(), disruptedFifo.waitTimesByOrder());
        Map<Integer, Integer> tableChanges = subtract(planned.waitTimesByTable(), disruptedFifo.waitTimesByTable());
        return new StrategyComparison(plan,
                planned.averageWaitMinutes() - disruptedFifo.averageWaitMinutes(),
                Math.subtractExact(planned.maxTableSpreadMinutes(), disruptedFifo.maxTableSpreadMinutes()),
                Math.subtractExact(planned.makespanMinutes(), disruptedFifo.makespanMinutes()),
                orderChanges, tableChanges);
    }

    private static <K extends Comparable<? super K>> Map<K, Integer> subtract(Map<K, Integer> value,
                                                                                Map<K, Integer> baseline) {
        if (!value.keySet().equals(baseline.keySet())) {
            throw new IllegalArgumentException("Strateji ve FIFO aynı sipariş/masa kümesini kapsamalıdır.");
        }
        Map<K, Integer> changes = new TreeMap<>();
        value.forEach((key, minutes) -> changes.put(key, Math.subtractExact(minutes, baseline.get(key))));
        return Collections.unmodifiableMap(changes);
    }

    private static IllegalArgumentException invalidPlan(String strategyName, String detail) {
        return new IllegalArgumentException("" + strategyName + " geçersiz RecoveryPlan döndürdü: " + detail);
    }

    private static String requiredText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " boş olamaz.");
        }
        return value;
    }
}
