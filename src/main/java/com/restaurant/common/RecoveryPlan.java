package com.restaurant.common;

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
import java.util.TreeSet;

/**
 * Immutable strategy result tied to the exact scenario and kitchen revision it was
 * calculated from. A newly generated plan must be unapproved; approval creates a
 * separate copy for KitchenService.
 */
public record RecoveryPlan(
        String planId,
        long sourceRevision,
        DisruptionScenario scenario,
        String strategyName,
        String recommendationReason,
        List<String> affectedOrderIds,
        List<PlannedTaskEntry> plannedTasks,
        Map<String, Integer> waitTimesByOrder,
        Map<Integer, Integer> waitTimesByTable,
        double averageWaitMinutes,
        int maxTableSpreadMinutes,
        boolean approved
) {
    private static final double AVERAGE_TOLERANCE = 1.0e-9;

    public RecoveryPlan {
        planId = required(planId, "planId");
        if (sourceRevision < 0) {
            throw new IllegalArgumentException("sourceRevision negatif olamaz.");
        }
        Objects.requireNonNull(scenario, "scenario null olamaz.");
        strategyName = required(strategyName, "strategyName");
        recommendationReason = required(recommendationReason, "recommendationReason");
        affectedOrderIds = immutableIds(affectedOrderIds);
        plannedTasks = immutableTasks(plannedTasks);
        waitTimesByOrder = immutableOrderWaits(waitTimesByOrder);
        waitTimesByTable = immutableTableWaits(waitTimesByTable);
        validatePlanConsistency(affectedOrderIds, plannedTasks, waitTimesByOrder,
                waitTimesByTable, averageWaitMinutes, maxTableSpreadMinutes);
    }

    /**
     * Checks that this result is the unapproved plan expected from the supplied
     * snapshot, scenario, and strategy. Engines should call this on every strategy result.
     *
     * @throws IllegalArgumentException if the strategy returned a mismatched or approved plan
     */
    public RecoveryPlan validateFor(KitchenSnapshot snapshot, DisruptionScenario expectedScenario,
                                    String expectedStrategyName) {
        Objects.requireNonNull(snapshot, "snapshot null olamaz.");
        Objects.requireNonNull(expectedScenario, "expectedScenario null olamaz.");
        String requiredStrategyName = required(expectedStrategyName, "expectedStrategyName");
        if (sourceRevision != snapshot.revision()) {
            throw new IllegalArgumentException("Plan farklı bir mutfak revision'ı için hesaplanmış.");
        }
        if (!scenario.equals(expectedScenario)) {
            throw new IllegalArgumentException("Plan başka bir aksaklık senaryosu için hesaplanmış.");
        }
        if (!strategyName.equals(requiredStrategyName)) {
            throw new IllegalArgumentException("Plan strateji adı ile çalışan strateji eşleşmiyor.");
        }
        if (approved) {
            throw new IllegalArgumentException("Strateji onaylı plan üretemez; yeni plan approved=false olmalıdır.");
        }
        return this;
    }

    /** Returns an approved immutable copy; repeated approval is idempotent. */
    public RecoveryPlan approve() {
        if (approved) {
            return this;
        }
        return new RecoveryPlan(
                planId,
                sourceRevision,
                scenario,
                strategyName,
                recommendationReason,
                affectedOrderIds,
                plannedTasks,
                waitTimesByOrder,
                waitTimesByTable,
                averageWaitMinutes,
                maxTableSpreadMinutes,
                true
        );
    }

    private static String required(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " boş olamaz.");
        }
        return value.strip();
    }

    private static List<String> immutableIds(List<String> values) {
        Objects.requireNonNull(values, "affectedOrderIds null olamaz.");
        List<String> normalized = new ArrayList<>(values.size());
        Set<String> seen = new HashSet<>();
        for (String value : values) {
            String id = required(value, "affectedOrderId");
            if (!seen.add(id)) {
                throw new IllegalArgumentException("affectedOrderIds içinde tekrar var: " + id);
            }
            normalized.add(id);
        }
        return List.copyOf(normalized);
    }

    private static List<PlannedTaskEntry> immutableTasks(List<PlannedTaskEntry> values) {
        Objects.requireNonNull(values, "plannedTasks null olamaz.");
        List<PlannedTaskEntry> tasks = List.copyOf(values);
        Set<String> taskIds = new HashSet<>();
        for (PlannedTaskEntry task : tasks) {
            if (!taskIds.add(task.taskId())) {
                throw new IllegalArgumentException("plannedTasks içinde taskId tekrarlanıyor: " + task.taskId());
            }
        }
        return tasks;
    }

    private static Map<String, Integer> immutableOrderWaits(Map<String, Integer> values) {
        Objects.requireNonNull(values, "waitTimesByOrder null olamaz.");
        Map<String, Integer> normalized = new TreeMap<>();
        values.forEach((idValue, waitValue) -> {
            String id = required(idValue, "waitTimesByOrder orderId");
            int wait = nonNegative(Objects.requireNonNull(waitValue, "waitTimesByOrder değeri null olamaz."),
                    "waitTimesByOrder değeri");
            if (normalized.putIfAbsent(id, wait) != null) {
                throw new IllegalArgumentException("waitTimesByOrder içinde normalize edildikten sonra tekrar var: " + id);
            }
        });
        return Collections.unmodifiableMap(normalized);
    }

    private static Map<Integer, Integer> immutableTableWaits(Map<Integer, Integer> values) {
        Objects.requireNonNull(values, "waitTimesByTable null olamaz.");
        Map<Integer, Integer> normalized = new TreeMap<>();
        values.forEach((tableValue, waitValue) -> {
            int table = Objects.requireNonNull(tableValue, "waitTimesByTable masa numarası null olamaz.");
            if (table <= 0) {
                throw new IllegalArgumentException("waitTimesByTable masa numaraları pozitif olmalıdır.");
            }
            int wait = nonNegative(Objects.requireNonNull(waitValue, "waitTimesByTable değeri null olamaz."),
                    "waitTimesByTable değeri");
            normalized.put(table, wait);
        });
        return Collections.unmodifiableMap(normalized);
    }

    private static int nonNegative(int value, String fieldName) {
        if (value < 0) {
            throw new IllegalArgumentException(fieldName + " negatif olamaz.");
        }
        return value;
    }

    private static void validatePlanConsistency(List<String> affectedOrderIds,
                                               List<PlannedTaskEntry> plannedTasks,
                                               Map<String, Integer> waitTimesByOrder,
                                               Map<Integer, Integer> waitTimesByTable,
                                               double averageWaitMinutes,
                                               int maxTableSpreadMinutes) {
        if (!Double.isFinite(averageWaitMinutes) || averageWaitMinutes < 0.0) {
            throw new IllegalArgumentException("averageWaitMinutes sonlu ve negatif olmayan bir sayı olmalıdır.");
        }
        if (maxTableSpreadMinutes < 0) {
            throw new IllegalArgumentException("maxTableSpreadMinutes negatif olamaz.");
        }
        if (!waitTimesByOrder.keySet().containsAll(affectedOrderIds)) {
            throw new IllegalArgumentException("Etkilenen her siparişin bekleme metriği bulunmalıdır.");
        }

        double expectedAverage = waitTimesByOrder.values().stream()
                .mapToLong(Integer::longValue).average().orElse(0.0);
        if (Math.abs(expectedAverage - averageWaitMinutes) > AVERAGE_TOLERANCE) {
            throw new IllegalArgumentException("averageWaitMinutes, sipariş bekleme sürelerinin ortalamasıyla eşleşmiyor.");
        }

        Map<String, Integer> tableByOrder = new HashMap<>();
        Map<StationType, Set<Integer>> positionsByStation = new EnumMap<>(StationType.class);
        for (PlannedTaskEntry task : plannedTasks) {
            Integer orderWait = waitTimesByOrder.get(task.orderId());
            if (orderWait == null || orderWait < task.estimatedEndMinute()) {
                throw new IllegalArgumentException("Her planlanan görevin sipariş metriği bitiş zamanını kapsamalıdır: "
                        + task.taskId());
            }
            Integer tableWait = waitTimesByTable.get(task.tableNumber());
            if (tableWait == null || tableWait < task.estimatedEndMinute()) {
                throw new IllegalArgumentException("Her planlanan görevin masa metriği bitiş zamanını kapsamalıdır: "
                        + task.taskId());
            }
            Integer existingTable = tableByOrder.putIfAbsent(task.orderId(), task.tableNumber());
            if (existingTable != null && existingTable != task.tableNumber()) {
                throw new IllegalArgumentException("Bir siparişin görevleri farklı masa numaraları taşıyamaz: "
                        + task.orderId());
            }
            Set<Integer> positions = positionsByStation.computeIfAbsent(task.stationType(), ignored -> new TreeSet<>());
            if (!positions.add(task.newQueuePosition())) {
                throw new IllegalArgumentException("Bir istasyonda yeni kuyruk pozisyonu tekrarlanıyor: "
                        + task.stationType());
            }
        }
        positionsByStation.forEach((station, positions) -> {
            int expectedPosition = 0;
            for (int position : positions) {
                if (position != expectedPosition++) {
                    throw new IllegalArgumentException("Yeni kuyruk pozisyonları istasyon başına 0'dan kesintisiz olmalıdır: "
                            + station);
                }
            }
        });
    }
}
