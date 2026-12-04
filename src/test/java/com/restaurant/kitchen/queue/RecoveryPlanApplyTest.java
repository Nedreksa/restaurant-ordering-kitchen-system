package com.restaurant.kitchen.queue;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.ItemStatus;
import com.restaurant.common.KitchenErrorCode;
import com.restaurant.common.KitchenOperationException;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.common.PlannedTaskEntry;
import com.restaurant.common.RecoveryPlan;
import com.restaurant.common.StationSnapshot;
import com.restaurant.common.StationType;
import com.restaurant.kitchen.TestOrders;
import com.restaurant.kitchen.command.CommandKitchenOperations;
import com.restaurant.kitchen.command.CommandRecord;
import com.restaurant.kitchen.service.KitchenFacade;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.restaurant.common.StationType.FRYER;
import static com.restaurant.common.StationType.GRILL;
import static com.restaurant.kitchen.TestOrders.line;
import static org.junit.jupiter.api.Assertions.*;

/**
 * PROJECT_GUIDE bölüm 7 demo verisiyle kurtarma planı uygulama testleri (AC08-AC10).
 */
class RecoveryPlanApplyTest {

    private static final DisruptionScenario FRYER_OUTAGE =
            new DisruptionScenario("FRYER-5", "Fritöz 5 dk kapalı", FRYER, 5, 1.0, "");

    private KitchenFacade kitchen;

    @BeforeEach
    void loadGuideFixture() {
        kitchen = new KitchenFacade(Map.of(FRYER, 1, GRILL, 1));
        kitchen.submitOrder(TestOrders.order("ORD-1", 1, line("F1", FRYER, 8), line("G1", GRILL, 3)));
        kitchen.submitOrder(TestOrders.order("ORD-2", 2, line("F2", FRYER, 2), line("G2", GRILL, 7)));
        kitchen.submitOrder(TestOrders.order("ORD-3", 3, line("F3", FRYER, 3), line("G3", GRILL, 2)));
    }

    @Test
    void approvedPlanAppliesScenarioAndQueueOrderTogether() {
        // AC08: TableSync sırası FRYER F2,F1,F3 / GRILL G2,G1,G3 + fritöz 5 dk kesinti
        long revision = kitchen.revision();
        RecoveryPlan plan = plan("PLAN-TS", FRYER_OUTAGE, Map.of(
                FRYER, List.of("F2", "F1", "F3"), GRILL, List.of("G2", "G1", "G3"))).approve();

        kitchen.applyRecoveryPlan(plan);

        KitchenSnapshot after = kitchen.createSnapshot();
        assertEquals(List.of("F2", "F1", "F3"), queued(after, FRYER));
        assertEquals(List.of("G2", "G1", "G3"), queued(after, GRILL));
        StationSnapshot fryer = after.getStation(FRYER).orElseThrow();
        assertFalse(fryer.operational());
        assertEquals(5, fryer.outageRemainingMinutes());
        assertTrue(fryer.queuedTasks().stream().allMatch(t -> t.status() == ItemStatus.DELAYED));
        assertTrue(after.getStation(GRILL).orElseThrow().operational());
        assertEquals(revision + 1, after.revision());

        RecoveryReport report = kitchen.lastRecoveryReport().orElseThrow();
        assertEquals(List.of("F1", "F2", "F3"), report.queueBefore().get(FRYER));
        assertEquals(List.of("F2", "F1", "F3"), report.queueAfter().get(FRYER));
        assertEquals(java.util.Set.of(FRYER, GRILL), report.reorderedStations());
        assertTrue(report.remainingChanges().isEmpty(), "Çarpan 1 iken süre değişmez.");
    }

    @Test
    void stationRecoversAfterOutageAndKeepsNewOrder() {
        kitchen.applyRecoveryPlan(plan("PLAN-TS", FRYER_OUTAGE, Map.of(
                FRYER, List.of("F2", "F1", "F3"), GRILL, List.of("G2", "G1", "G3"))).approve());

        assertError(KitchenErrorCode.STATION_UNAVAILABLE, () -> kitchen.startTask("F2"));
        kitchen.advanceMinutes(5);
        kitchen.startTask("F2");

        assertEquals(List.of("F1", "F3"), queued(kitchen.createSnapshot(), FRYER));
        assertEquals(ItemStatus.QUEUED, kitchen.createSnapshot().getStation(FRYER).orElseThrow()
                .queuedTasks().getFirst().status());
    }

    @Test
    void loadMultiplierScalesUnfinishedTargetWorkOnceAndKeepsActiveTaskInPlace() {
        kitchen.startTask("F1"); // F1 aktif: kalan 8 dk
        DisruptionScenario slowFryer = new DisruptionScenario("FRYER-SLOW", "Fritöz yavaş", FRYER, 0, 1.5, "");
        RecoveryPlan plan = plan("PLAN-LB", slowFryer, Map.of(
                FRYER, List.of("F2", "F3"), GRILL, List.of("G3", "G1", "G2"))).approve();

        kitchen.applyRecoveryPlan(plan);

        StationSnapshot fryer = kitchen.createSnapshot().getStation(FRYER).orElseThrow();
        assertEquals("F1", fryer.activeTasks().getFirst().taskId(), "Aktif iş yerinde kalır.");
        assertEquals(12, fryer.activeTasks().getFirst().remainingMinutes(), "ceil(8 x 1.5) = 12");
        assertEquals(List.of(3, 5), fryer.queuedTasks().stream().map(KitchenTaskSnapshot::remainingMinutes).toList(),
                "F2: ceil(2 x 1.5) = 3, F3: ceil(3 x 1.5) = 5");
        assertEquals(List.of(2, 3, 7), kitchen.createSnapshot().getStation(GRILL).orElseThrow().queuedTasks()
                .stream().map(KitchenTaskSnapshot::remainingMinutes).toList(), "Hedef dışı istasyon değişmez.");
        assertEquals(List.of(8, 12), kitchen.lastRecoveryReport().orElseThrow().remainingChanges().get("F1"));
    }

    @Test
    void reappliedPlanIsRejectedAndMultiplierIsNotAppliedTwice() {
        // AC10: tekrar kullanılan plan
        DisruptionScenario slowFryer = new DisruptionScenario("FRYER-SLOW", "Fritöz yavaş", FRYER, 0, 2.0, "");
        RecoveryPlan plan = plan("PLAN-1", slowFryer, Map.of(
                FRYER, List.of("F1", "F2", "F3"), GRILL, List.of("G1", "G2", "G3"))).approve();
        kitchen.applyRecoveryPlan(plan);
        KitchenSnapshot before = kitchen.createSnapshot();

        assertError(KitchenErrorCode.PLAN_ALREADY_APPLIED, () -> kitchen.applyRecoveryPlan(plan));

        assertSameKitchen(before, kitchen.createSnapshot());
        assertEquals(16, kitchen.createSnapshot().getStation(FRYER).orElseThrow()
                .queuedTasks().getFirst().remainingMinutes(), "8 x 2 = 16, ikinci kez çarpılmaz.");
    }

    @Test
    void stalePlanIsRejectedAndNewLiveStateIsKept() {
        // AC09: prova ile onay arasında yeni sipariş
        RecoveryPlan plan = plan("PLAN-TS", FRYER_OUTAGE, Map.of(
                FRYER, List.of("F2", "F1", "F3"), GRILL, List.of("G2", "G1", "G3"))).approve();
        kitchen.submitOrder(TestOrders.order("ORD-4", 4, line("F4", FRYER, 4)));
        KitchenSnapshot before = kitchen.createSnapshot();

        assertError(KitchenErrorCode.STALE_PLAN, () -> kitchen.applyRecoveryPlan(plan));

        assertSameKitchen(before, kitchen.createSnapshot());
        assertEquals(List.of("F1", "F2", "F3", "F4"), queued(kitchen.createSnapshot(), FRYER));
    }

    @Test
    void unapprovedPlanIsRejected() {
        KitchenSnapshot before = kitchen.createSnapshot();

        assertError(KitchenErrorCode.PLAN_NOT_APPROVED, () -> kitchen.applyRecoveryPlan(plan("PLAN-X", FRYER_OUTAGE,
                Map.of(FRYER, List.of("F2", "F1", "F3"), GRILL, List.of("G2", "G1", "G3")))));

        assertSameKitchen(before, kitchen.createSnapshot());
        assertTrue(kitchen.lastRecoveryReport().isEmpty());
    }

    @Test
    void planMissingAPendingTaskIsRejectedWithoutPartialChange() {
        assertInvalidWithoutChange(plan("PLAN-MISSING", FRYER_OUTAGE, Map.of(
                FRYER, List.of("F2", "F1"), GRILL, List.of("G2", "G1", "G3"))).approve());
    }

    @Test
    void planWithTaskNoLongerInKitchenIsRejected() {
        assertInvalidWithoutChange(planFromEntries("PLAN-GHOST", FRYER_OUTAGE, List.of(
                entry("F1", "ORD-1", 1, FRYER, 0), entry("F2", "ORD-2", 2, FRYER, 1),
                entry("F3", "ORD-3", 3, FRYER, 2), entry("F9", "ORD-9", 9, FRYER, 3),
                entry("G1", "ORD-1", 1, GRILL, 0), entry("G2", "ORD-2", 2, GRILL, 1),
                entry("G3", "ORD-3", 3, GRILL, 2))).approve());
    }

    @Test
    void planMovingTaskToAnotherStationIsRejected() {
        assertInvalidWithoutChange(planFromEntries("PLAN-MOVE", FRYER_OUTAGE, List.of(
                entry("F2", "ORD-2", 2, FRYER, 0), entry("F3", "ORD-3", 3, FRYER, 1),
                entry("F1", "ORD-1", 1, GRILL, 0), entry("G1", "ORD-1", 1, GRILL, 1),
                entry("G2", "ORD-2", 2, GRILL, 2), entry("G3", "ORD-3", 3, GRILL, 3))).approve());
    }

    @Test
    void planCannotReorderActiveTask() {
        kitchen.startTask("F1");

        assertInvalidWithoutChange(plan("PLAN-ACTIVE", FRYER_OUTAGE, Map.of(
                FRYER, List.of("F2", "F1", "F3"), GRILL, List.of("G2", "G1", "G3"))).approve());
    }

    @Test
    void planForMissingTargetStationIsRejected() {
        DisruptionScenario ovenOutage = new DisruptionScenario("OVEN-5", "Fırın kapalı", StationType.OVEN, 5, 1.0, "");

        assertInvalidWithoutChange(plan("PLAN-OVEN", ovenOutage, Map.of(
                FRYER, List.of("F1", "F2", "F3"), GRILL, List.of("G1", "G2", "G3"))).approve());
    }

    @Test
    void commandRoutedServiceRecordsPlanApplication() {
        CommandKitchenOperations service = new CommandKitchenOperations(kitchen);
        RecoveryPlan plan = plan("PLAN-TS", FRYER_OUTAGE, Map.of(
                FRYER, List.of("F2", "F1", "F3"), GRILL, List.of("G2", "G1", "G3"))).approve();

        service.applyRecoveryPlan(plan);
        assertThrows(KitchenOperationException.class, () -> service.applyRecoveryPlan(plan));

        List<CommandRecord> history = service.commandHistory();
        assertEquals("Kurtarma planını uygula: PLAN-TS", history.getFirst().description());
        assertEquals(List.of(true, false), history.stream().map(CommandRecord::success).toList());
        assertEquals(KitchenErrorCode.PLAN_ALREADY_APPLIED, history.get(1).errorCode());
        assertEquals(List.of("F2", "F1", "F3"), queued(service.createSnapshot(), FRYER));
    }

    // ---- yardımcılar ----

    private void assertInvalidWithoutChange(RecoveryPlan plan) {
        KitchenSnapshot before = kitchen.createSnapshot();

        assertError(KitchenErrorCode.INVALID_PLAN, () -> kitchen.applyRecoveryPlan(plan));

        assertSameKitchen(before, kitchen.createSnapshot());
        assertTrue(kitchen.lastRecoveryReport().isEmpty());
    }

    /** Verilen istasyon sıralarından, mevcut revision için tutarlı metriklerle plan üretir. */
    private RecoveryPlan plan(String planId, DisruptionScenario scenario, Map<StationType, List<String>> order) {
        Map<String, KitchenTaskSnapshot> live = new HashMap<>();
        kitchen.createSnapshot().stations().values().forEach(station -> station.queuedTasks()
                .forEach(task -> live.put(task.taskId(), task)));
        List<PlannedTaskEntry> entries = new ArrayList<>();
        order.forEach((station, ids) -> {
            for (int position = 0; position < ids.size(); position++) {
                String id = ids.get(position);
                KitchenTaskSnapshot task = live.get(id);
                String orderId = task == null ? "ORD-X" : task.orderId();
                int table = task == null ? 1 : task.tableNumber();
                entries.add(entry(id, orderId, table, station, position));
            }
        });
        return planFromEntries(planId, scenario, entries);
    }

    private RecoveryPlan planFromEntries(String planId, DisruptionScenario scenario, List<PlannedTaskEntry> entries) {
        Map<String, Integer> byOrder = new HashMap<>();
        Map<Integer, Integer> byTable = new HashMap<>();
        for (PlannedTaskEntry entry : entries) {
            byOrder.merge(entry.orderId(), entry.estimatedEndMinute(), Math::max);
            byTable.merge(entry.tableNumber(), entry.estimatedEndMinute(), Math::max);
        }
        double average = byOrder.values().stream().mapToLong(Integer::longValue).average().orElse(0.0);
        return new RecoveryPlan(planId, kitchen.revision(), scenario, "TestStrategy", "Test planı",
                List.of(), entries, byOrder, byTable, average, 0, false);
    }

    private static PlannedTaskEntry entry(String taskId, String orderId, int table, StationType station, int position) {
        return new PlannedTaskEntry(taskId, orderId, table, station, position, position, position + 1);
    }

    private static List<String> queued(KitchenSnapshot snapshot, StationType type) {
        return snapshot.getStation(type).orElseThrow().queuedTasks().stream()
                .map(KitchenTaskSnapshot::taskId).toList();
    }

    private static void assertSameKitchen(KitchenSnapshot expected, KitchenSnapshot actual) {
        assertEquals(expected.revision(), actual.revision());
        assertEquals(expected.simulatedMinute(), actual.simulatedMinute());
        assertEquals(expected.stations(), actual.stations());
    }

    private static void assertError(KitchenErrorCode code, Executable action) {
        var exception = assertThrows(KitchenOperationException.class, action);
        assertEquals(code, exception.getErrorCode());
    }
}
