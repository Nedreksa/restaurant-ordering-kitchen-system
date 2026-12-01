package com.restaurant.common;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RecoveryPlanTest {
    private static final LocalDateTime CAPTURED_AT = LocalDateTime.of(2026, 12, 1, 12, 0);

    @Test
    void acceptsAValidPlanAndKeepsEachStationQueuePositionsIndependent() {
        var tasks = List.of(
                task("F1", "ORD-1", 5, StationType.FRYER, 0, 0, 8),
                task("F2", "ORD-2", 6, StationType.FRYER, 1, 0, 7),
                task("G1", "ORD-3", 7, StationType.GRILL, 0, 0, 3));
        var plan = plan("PLAN-1", 4, scenario("FRYER-OUTAGE", 5, 1.0), "TableSync", "Masaları eşleştir.",
                List.of(" ORD-1 "), tasks,
                Map.of("ORD-1", 8, "ORD-2", 7, "ORD-3", 3), Map.of(5, 8, 6, 7, 7, 3), 6.0, 2, false);

        assertEquals(List.of("ORD-1"), plan.affectedOrderIds());
        assertEquals("F1", plan.plannedTasks().getFirst().taskId());
        assertEquals(List.of(0, 1), plan.plannedTasks().stream()
                .filter(entry -> entry.stationType() == StationType.FRYER)
                .map(PlannedTaskEntry::newQueuePosition).toList());
        assertEquals(0, plan.plannedTasks().getLast().newQueuePosition());
        assertEquals(Map.of(5, 8, 6, 7, 7, 3), plan.waitTimesByTable());
        assertEquals(6.0, plan.averageWaitMinutes());
    }

    @Test
    void acceptsAnEmptyKitchenPlanAndAnExplicitNoOpScenario() {
        var noOp = scenario("NO-OP", 0, 1.0);
        var plan = plan("PLAN-EMPTY", 0, noOp, "LoadBalancing", "Bekleyen iş yok.",
                List.of(), List.of(), Map.of(), Map.of(), 0.0, 0, false);

        assertTrue(plan.plannedTasks().isEmpty());
        assertTrue(plan.affectedOrderIds().isEmpty());
        assertEquals(0, plan.averageWaitMinutes());
        assertEquals(0, plan.maxTableSpreadMinutes());
        assertSame(plan, plan.validateFor(snapshot(0), noOp, "LoadBalancing"));
    }

    @Test
    void normalizesTextAndReturnsDeterministicallyOrderedImmutableCollections() {
        var orderWaits = new HashMap<String, Integer>();
        orderWaits.put("ORD-2", 8);
        orderWaits.put("ORD-1", 4);
        var tableWaits = new HashMap<Integer, Integer>();
        tableWaits.put(9, 8);
        tableWaits.put(2, 4);
        var ids = new ArrayList<>(List.of(" ORD-2 ", "ORD-1"));
        var tasks = new ArrayList<>(List.of(
                task("T2", "ORD-2", 9, StationType.GRILL, 0, 0, 8),
                task("T1", "ORD-1", 2, StationType.FRYER, 0, 0, 4)));

        var plan = plan(" PLAN-1 ", 4, scenario("FRYER", 2, 1.0), " TableSync ", " Reason ",
                ids, tasks, orderWaits, tableWaits, 6.0, 1, false);
        ids.clear();
        tasks.clear();
        orderWaits.clear();
        tableWaits.clear();

        assertEquals("PLAN-1", plan.planId());
        assertEquals("TableSync", plan.strategyName());
        assertEquals("Reason", plan.recommendationReason());
        assertEquals(List.of("ORD-2", "ORD-1"), plan.affectedOrderIds());
        assertEquals(List.of("ORD-1", "ORD-2"), plan.waitTimesByOrder().keySet().stream().toList());
        assertEquals(List.of(2, 9), plan.waitTimesByTable().keySet().stream().toList());
        assertEquals(2, plan.plannedTasks().size());
        assertThrows(UnsupportedOperationException.class, () -> plan.affectedOrderIds().clear());
        assertThrows(UnsupportedOperationException.class, () -> plan.plannedTasks().clear());
        assertThrows(UnsupportedOperationException.class, () -> plan.waitTimesByOrder().clear());
        assertThrows(UnsupportedOperationException.class, () -> plan.waitTimesByTable().clear());
    }

    @Test
    void rejectsMissingOrInvalidTopLevelFields() {
        var scenario = scenario("FRYER", 1, 1.0);
        assertThrows(IllegalArgumentException.class, () -> plan(" ", 0, scenario, "S", "R",
                List.of(), List.of(), Map.of(), Map.of(), 0, 0, false));
        assertThrows(IllegalArgumentException.class, () -> plan("P", -1, scenario, "S", "R",
                List.of(), List.of(), Map.of(), Map.of(), 0, 0, false));
        assertThrows(NullPointerException.class, () -> plan("P", 0, null, "S", "R",
                List.of(), List.of(), Map.of(), Map.of(), 0, 0, false));
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, " ", "R",
                List.of(), List.of(), Map.of(), Map.of(), 0, 0, false));
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", " ",
                List.of(), List.of(), Map.of(), Map.of(), 0, 0, false));
        assertThrows(NullPointerException.class, () -> plan("P", 0, scenario, "S", "R",
                null, List.of(), Map.of(), Map.of(), 0, 0, false));
        assertThrows(NullPointerException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), null, Map.of(), Map.of(), 0, 0, false));
        assertThrows(NullPointerException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(), null, Map.of(), 0, 0, false));
        assertThrows(NullPointerException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(), Map.of(), null, 0, 0, false));
    }

    @Test
    void rejectsBlankRepeatedAndNullAffectedOrderIds() {
        var scenario = scenario("FRYER", 1, 1.0);
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(" "), List.of(), Map.of(), Map.of(), 0, 0, false));
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                java.util.Arrays.asList("ORD-1", null), List.of(), Map.of(), Map.of(), 0, 0, false));
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of("ORD-1", " ORD-1 "), List.of(), Map.of("ORD-1", 0), Map.of(), 0, 0, false));
    }

    @Test
    void rejectsInvalidOrderAndTableWaitMaps() {
        var scenario = scenario("FRYER", 1, 1.0);
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(), Map.of(" ", 0), Map.of(), 0, 0, false));
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(), Map.of("ORD-1", -1), Map.of(), 0, 0, false));
        assertThrows(NullPointerException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(), nullableOrderWaits(), Map.of(), 0, 0, false));
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(), duplicateNormalizedOrderWaits(), Map.of(), 0, 0, false));
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(), Map.of(), Map.of(0, 0), 0, 0, false));
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(), Map.of(), Map.of(1, -1), 0, 0, false));
        assertThrows(NullPointerException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(), Map.of(), nullableTableWaits(), 0, 0, false));
    }

    @Test
    void rejectsNonFiniteNegativeOrInconsistentMetrics() {
        var scenario = scenario("FRYER", 1, 1.0);
        for (double invalidAverage : new double[]{Double.NaN, Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY, -0.1, 5.0}) {
            assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                    List.of("ORD-1"), List.of(), Map.of("ORD-1", 4), Map.of(),
                    invalidAverage, 0, false));
        }
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(), Map.of(), Map.of(), 1.0, 0, false));
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of("ORD-1"), List.of(), Map.of(), Map.of(), 0, 0, false));
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(), Map.of("ORD-1", 4), Map.of(), 4, -1, false));
    }

    @Test
    void rejectsPlansWithMissingOrContradictoryTaskMetrics() {
        var scenario = scenario("FRYER", 1, 1.0);
        var task = task("TASK-1", "ORD-1", 5, StationType.FRYER, 0, 2, 8);
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(task), Map.of(), Map.of(5, 8), 0, 0, false));
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(task), Map.of("ORD-1", 7), Map.of(5, 8), 7, 0, false));
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(task), Map.of("ORD-1", 8), Map.of(5, 7), 8, 0, false));
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(task, task), Map.of("ORD-1", 8), Map.of(5, 8), 8, 0, false));
        var otherTable = task("TASK-2", "ORD-1", 6, StationType.GRILL, 0, 0, 8);
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(task, otherTable), Map.of("ORD-1", 8), Map.of(5, 8, 6, 8),
                8, 0, false));
    }

    @Test
    void requiresUniqueContiguousQueuePositionsPerStation() {
        var scenario = scenario("FRYER", 1, 1.0);
        var first = task("F1", "ORD-1", 5, StationType.FRYER, 0, 0, 4);
        var duplicatePosition = task("F2", "ORD-2", 6, StationType.FRYER, 0, 0, 5);
        var gap = task("F3", "ORD-3", 7, StationType.FRYER, 2, 0, 6);
        var orderWaits = Map.of("ORD-1", 4, "ORD-2", 5, "ORD-3", 6);
        var tableWaits = Map.of(5, 4, 6, 5, 7, 6);

        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(first, duplicatePosition), orderWaits, tableWaits, 4.5, 0, false));
        assertThrows(IllegalArgumentException.class, () -> plan("P", 0, scenario, "S", "R",
                List.of(), List.of(first, gap), orderWaits, tableWaits, 5.0, 0, false));
    }

    @Test
    void validateForAcceptsOnlyTheExpectedUnapprovedStrategyResult() {
        var scenario = scenario("FRYER", 5, 1.0);
        var plan = validPlan(scenario);
        assertSame(plan, plan.validateFor(snapshot(4), scenario, "TableSync"));
        assertThrows(IllegalArgumentException.class, () -> plan.validateFor(snapshot(5), scenario, "TableSync"));
        assertThrows(IllegalArgumentException.class, () -> plan.validateFor(snapshot(4), scenario("OVEN", 5, 1.0), "TableSync"));
        assertThrows(IllegalArgumentException.class, () -> plan.validateFor(snapshot(4), scenario, "LoadBalancing"));
        assertThrows(IllegalArgumentException.class, () -> plan.approve().validateFor(snapshot(4), scenario, "TableSync"));
        assertThrows(NullPointerException.class, () -> plan.validateFor(null, scenario, "TableSync"));
    }

    @Test
    void approvalReturnsAnApprovedCopyWithoutChangingTheDraftAndIsIdempotent() {
        var draft = validPlan(scenario("FRYER", 5, 1.0));
        var approved = draft.approve();

        assertNotSame(draft, approved);
        assertFalse(draft.approved());
        assertTrue(approved.approved());
        assertEquals(draft.planId(), approved.planId());
        assertEquals(draft.sourceRevision(), approved.sourceRevision());
        assertEquals(draft.scenario(), approved.scenario());
        assertSame(approved, approved.approve());
    }

    @Test
    void plannedTaskEntryNormalizesIdsAndRejectsInvalidBoundaries() {
        var normalized = new PlannedTaskEntry(" TASK-1 ", " ORD-1 ", 5, StationType.FRYER, 0, 0, 3);
        assertEquals("TASK-1", normalized.taskId());
        assertEquals("ORD-1", normalized.orderId());

        assertThrows(IllegalArgumentException.class, () -> task(" ", "ORD-1", 5, StationType.FRYER, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> task("T", " ", 5, StationType.FRYER, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> task("T", "ORD-1", 0, StationType.FRYER, 0, 0, 1));
        assertThrows(NullPointerException.class, () -> task("T", "ORD-1", 5, null, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> task("T", "ORD-1", 5, StationType.FRYER, -1, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> task("T", "ORD-1", 5, StationType.FRYER, 0, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> task("T", "ORD-1", 5, StationType.FRYER, 0, 2, 1));
    }

    private static RecoveryPlan validPlan(DisruptionScenario scenario) {
        return plan("PLAN-1", 4, scenario, "TableSync", "Masa içi farkı azalt.",
                List.of("ORD-1"), List.of(task("TASK-1", "ORD-1", 5, StationType.FRYER, 0, 5, 11)),
                Map.of("ORD-1", 11), Map.of(5, 11), 11.0, 2, false);
    }

    private static RecoveryPlan plan(String id, long sourceRevision, DisruptionScenario scenario,
                                     String strategyName, String reason, List<String> affectedOrderIds,
                                     List<PlannedTaskEntry> tasks, Map<String, Integer> orderWaits,
                                     Map<Integer, Integer> tableWaits, double average, int spread, boolean approved) {
        return new RecoveryPlan(id, sourceRevision, scenario, strategyName, reason, affectedOrderIds,
                tasks, orderWaits, tableWaits, average, spread, approved);
    }

    private static PlannedTaskEntry task(String taskId, String orderId, int table, StationType station,
                                         int position, int start, int end) {
        return new PlannedTaskEntry(taskId, orderId, table, station, position, start, end);
    }

    private static DisruptionScenario scenario(String id, int outage, double multiplier) {
        return new DisruptionScenario(id, id, StationType.FRYER, outage, multiplier, "test");
    }

    private static KitchenSnapshot snapshot(long revision) {
        return new KitchenSnapshot(CAPTURED_AT, Map.of(), revision, 0);
    }

    private static Map<String, Integer> nullableOrderWaits() {
        var values = new HashMap<String, Integer>();
        values.put("ORD-1", null);
        return values;
    }

    private static Map<String, Integer> duplicateNormalizedOrderWaits() {
        var values = new HashMap<String, Integer>();
        values.put("ORD-1", 1);
        values.put(" ORD-1 ", 1);
        return values;
    }

    private static Map<Integer, Integer> nullableTableWaits() {
        var values = new HashMap<Integer, Integer>();
        values.put(5, null);
        return values;
    }
}
