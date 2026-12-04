package com.restaurant.kitchen.service;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.ItemStatus;
import com.restaurant.common.KitchenErrorCode;
import com.restaurant.common.KitchenOperationException;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.common.RecoveryPlan;
import com.restaurant.common.StationType;
import com.restaurant.kitchen.TestOrders;
import com.restaurant.kitchen.state.OrderTransition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.restaurant.common.OrderStatus.*;
import static com.restaurant.kitchen.TestOrders.line;
import static org.junit.jupiter.api.Assertions.*;

class KitchenFacadeTest {

    @Test
    void submittedOrderIsPlacedAndRoutedToStations() {
        KitchenFacade kitchen = new KitchenFacade();

        kitchen.submitOrder(multiStationOrder("ORD-1"));

        assertEquals(Optional.of(PLACED), kitchen.getOrderStatus("ORD-1"));
        assertEquals(1, kitchen.revision());
        KitchenSnapshot snapshot = kitchen.createSnapshot();
        assertEquals(List.of("F1"), queuedIds(snapshot, StationType.FRYER));
        assertEquals(List.of("G1"), queuedIds(snapshot, StationType.GRILL));
    }

    @Test
    void duplicateOrderIsRejectedWithoutChanges() {
        KitchenFacade kitchen = new KitchenFacade();
        kitchen.submitOrder(multiStationOrder("ORD-1"));
        KitchenSnapshot before = kitchen.createSnapshot();

        assertError(KitchenErrorCode.DUPLICATE_ORDER, () -> kitchen.submitOrder(multiStationOrder("ORD-1")));

        assertSameKitchen(before, kitchen.createSnapshot());
    }

    @Test
    void multiStationOrderFollowsFullLifecycle() {
        // AC04: ilk iş başlar -> PREPARING, son iş hazır -> READY, yalnızca READY teslim edilir
        KitchenFacade kitchen = new KitchenFacade();
        kitchen.submitOrder(multiStationOrder("ORD-1"));

        kitchen.startTask("F1");
        assertEquals(Optional.of(PREPARING), kitchen.getOrderStatus("ORD-1"));
        kitchen.startTask("G1");
        kitchen.advanceMinutes(3);
        kitchen.completeTask("G1");
        assertEquals(Optional.of(PREPARING), kitchen.getOrderStatus("ORD-1"), "F1 bitmeden READY olmamalı.");
        assertError(KitchenErrorCode.INVALID_TRANSITION, () -> kitchen.deliverOrder("ORD-1"));

        kitchen.advanceMinutes(5);
        kitchen.completeTask("F1");
        assertEquals(Optional.of(READY), kitchen.getOrderStatus("ORD-1"));

        kitchen.deliverOrder("ORD-1");
        assertEquals(Optional.of(DELIVERED), kitchen.getOrderStatus("ORD-1"));
        KitchenSnapshot snapshot = kitchen.createSnapshot();
        assertTrue(snapshot.stations().values().stream().allMatch(s -> s.readyTasks().isEmpty()
                && s.activeTasks().isEmpty() && s.queuedTasks().isEmpty()),
                "Teslim edilen siparişin görevleri planlama görüntüsünden çıkar.");

        List<OrderTransition> history = kitchen.orderHistory("ORD-1");
        assertEquals(List.of(PREPARING, READY, DELIVERED), history.stream().map(OrderTransition::to).toList());
        assertEquals(List.of(0, 8, 8), history.stream().map(OrderTransition::atMinute).toList());
    }

    @Test
    void invalidTransitionKeepsStateRevisionAndHistory() {
        // AC05: PLACED -> DELIVERED reddedilir
        KitchenFacade kitchen = new KitchenFacade();
        kitchen.submitOrder(multiStationOrder("ORD-1"));
        KitchenSnapshot before = kitchen.createSnapshot();

        assertError(KitchenErrorCode.INVALID_TRANSITION, () -> kitchen.deliverOrder("ORD-1"));

        assertEquals(Optional.of(PLACED), kitchen.getOrderStatus("ORD-1"));
        assertTrue(kitchen.orderHistory("ORD-1").isEmpty());
        assertSameKitchen(before, kitchen.createSnapshot());
    }

    @Test
    void stationRulesAreEnforcedThroughTheFacade() {
        KitchenFacade kitchen = new KitchenFacade();
        kitchen.submitOrder(TestOrders.order("ORD-1", 1, line("F1", StationType.FRYER, 8)));
        kitchen.submitOrder(TestOrders.order("ORD-2", 2, line("F2", StationType.FRYER, 2)));
        long revision = kitchen.revision();

        assertError(KitchenErrorCode.STATION_UNAVAILABLE, () -> kitchen.startTask("F2"));
        kitchen.startTask("F1");
        assertError(KitchenErrorCode.INVALID_TRANSITION, () -> kitchen.completeTask("F1"));
        assertError(KitchenErrorCode.UNKNOWN_TASK, () -> kitchen.startTask("X9"));
        assertError(KitchenErrorCode.UNKNOWN_ORDER, () -> kitchen.cancelOrder("ORD-9"));

        assertEquals(revision + 1, kitchen.revision(), "Yalnızca başarılı startTask revision artırır.");
    }

    @Test
    void cancelAllowedOnlyBeforeAnyTaskStarts() {
        KitchenFacade kitchen = new KitchenFacade();
        kitchen.submitOrder(multiStationOrder("ORD-1"));
        kitchen.submitOrder(TestOrders.order("ORD-2", 2, line("F2", StationType.FRYER, 2)));

        kitchen.cancelOrder("ORD-2");
        assertEquals(Optional.of(CANCELLED), kitchen.getOrderStatus("ORD-2"));
        assertEquals(List.of("F1"), queuedIds(kitchen.createSnapshot(), StationType.FRYER));

        kitchen.startTask("F1");
        assertError(KitchenErrorCode.INVALID_TRANSITION, () -> kitchen.cancelOrder("ORD-1"));
        assertEquals(Optional.of(PREPARING), kitchen.getOrderStatus("ORD-1"));
    }

    @Test
    void advanceMovesLogicalClockAndOnlyActiveTasks() {
        KitchenFacade kitchen = new KitchenFacade();
        kitchen.submitOrder(TestOrders.order("ORD-1", 1, line("F1", StationType.FRYER, 8)));
        kitchen.submitOrder(TestOrders.order("ORD-2", 2, line("F2", StationType.FRYER, 2)));
        kitchen.startTask("F1");

        kitchen.advanceMinutes(5);

        KitchenSnapshot snapshot = kitchen.createSnapshot();
        assertEquals(5, snapshot.simulatedMinute());
        assertEquals(3, snapshot.getStation(StationType.FRYER).orElseThrow().activeTasks().getFirst().remainingMinutes());
        assertEquals(2, snapshot.getStation(StationType.FRYER).orElseThrow().queuedTasks().getFirst().remainingMinutes());
        assertThrows(IllegalArgumentException.class, () -> kitchen.advanceMinutes(0));
    }

    @Test
    void snapshotIsIsolatedFromLaterChangesAndDoesNotBumpRevision() {
        // AC07 temeli: snapshot almak canlı durumu ve revision'ı değiştirmez
        KitchenFacade kitchen = new KitchenFacade();
        kitchen.submitOrder(multiStationOrder("ORD-1"));
        long revision = kitchen.revision();

        KitchenSnapshot snapshot = kitchen.createSnapshot();
        kitchen.createSnapshot();
        assertEquals(revision, kitchen.revision());
        assertEquals(revision, snapshot.revision());

        kitchen.startTask("F1");
        kitchen.advanceMinutes(8);
        kitchen.completeTask("F1");

        assertEquals(List.of("F1"), queuedIds(snapshot, StationType.FRYER), "Eski snapshot değişmemeli.");
        assertThrows(UnsupportedOperationException.class,
                () -> snapshot.getStation(StationType.FRYER).orElseThrow().queuedTasks().clear());
        KitchenTaskSnapshot ready = kitchen.createSnapshot().getStation(StationType.FRYER).orElseThrow()
                .readyTasks().getFirst();
        assertEquals(ItemStatus.READY, ready.status());
        assertEquals(8, ready.readyAtMinute());
    }

    @Test
    void unknownOrderStatusIsEmpty() {
        KitchenFacade kitchen = new KitchenFacade();

        assertEquals(Optional.empty(), kitchen.getOrderStatus("ORD-404"));
        assertEquals(Optional.empty(), kitchen.getOrderStatus(null));
    }

    @Test
    void unavailableStationRejectsWholeOrder() {
        KitchenFacade kitchen = new KitchenFacade(Map.of(StationType.FRYER, 1));

        assertError(KitchenErrorCode.STATION_UNAVAILABLE, () -> kitchen.submitOrder(multiStationOrder("ORD-1")));

        assertEquals(Optional.empty(), kitchen.getOrderStatus("ORD-1"));
        assertEquals(0, kitchen.revision());
        assertTrue(queuedIds(kitchen.createSnapshot(), StationType.FRYER).isEmpty());
    }

    @Test
    void unapprovedOrStalePlanIsRejectedWithoutChanges() {
        KitchenFacade kitchen = new KitchenFacade();
        kitchen.submitOrder(multiStationOrder("ORD-1"));
        KitchenSnapshot before = kitchen.createSnapshot();

        assertError(KitchenErrorCode.PLAN_NOT_APPROVED, () -> kitchen.applyRecoveryPlan(plan(kitchen.revision(), false)));
        assertError(KitchenErrorCode.STALE_PLAN, () -> kitchen.applyRecoveryPlan(plan(kitchen.revision() - 1, true)));

        assertSameKitchen(before, kitchen.createSnapshot());
    }

    // ---- yardımcılar ----

    private static com.restaurant.common.Order multiStationOrder(String orderId) {
        return TestOrders.order(orderId, 1, line("F1", StationType.FRYER, 8), line("G1", StationType.GRILL, 3));
    }

    private static List<String> queuedIds(KitchenSnapshot snapshot, StationType type) {
        return snapshot.getStation(type).orElseThrow().queuedTasks().stream()
                .map(KitchenTaskSnapshot::taskId).toList();
    }

    private static void assertSameKitchen(KitchenSnapshot expected, KitchenSnapshot actual) {
        assertEquals(expected.revision(), actual.revision());
        assertEquals(expected.simulatedMinute(), actual.simulatedMinute());
        assertEquals(expected.stations(), actual.stations());
    }

    private static RecoveryPlan plan(long sourceRevision, boolean approved) {
        DisruptionScenario scenario = new DisruptionScenario("FRYER-OUT", "Fritöz arızası",
                StationType.FRYER, 5, 1.0, "");
        return new RecoveryPlan("PLAN-1", sourceRevision, scenario, "Test", "Test planı",
                List.of(), List.of(), Map.of(), Map.of(), 0.0, 0, approved);
    }

    private static void assertError(KitchenErrorCode code, Executable action) {
        var exception = assertThrows(KitchenOperationException.class, action);
        assertEquals(code, exception.getErrorCode());
    }
}
