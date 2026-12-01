package com.restaurant.common;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CommonContractTest {

    private MenuItem sampleMenuItem() {
        return new MenuItem() {
            @Override public String getName() { return "Patates Kızartması"; }
            @Override public String getDescription() { return "Çıtır patates"; }
            @Override public BigDecimal getPrice() { return new BigDecimal("85.00"); }
            @Override public int getPrepTimeMinutes() { return 6; }
            @Override public StationType getStationType() { return StationType.FRYER; }
            @Override public List<String> getAddOns() { return List.of("Baharat"); }
        };
    }

    @Test
    void orderDefensivelyCopiesAndProtectsItemsList() {
        OrderItem item = new OrderItem("ITEM-1", sampleMenuItem(), 2, "Az tuzlu", 6, StationType.FRYER);
        List<OrderItem> mutableList = new ArrayList<>();
        mutableList.add(item);

        Order order = new Order(
                "ORD-1",
                5,
                mutableList,
                LocalDateTime.now(),
                "Hızlı olsun",
                OrderPriority.NORMAL,
                new BigDecimal("170.00")
        );

        mutableList.clear();
        assertEquals(1, order.items().size());
        assertThrows(UnsupportedOperationException.class, () -> order.items().add(item));
    }

    @Test
    void orderRejectsEmptyItemsOrInvalidTableNumber() {
        OrderItem item = new OrderItem("ITEM-1", sampleMenuItem(), 1, "", 6, StationType.FRYER);

        assertThrows(IllegalArgumentException.class, () -> new Order(
                "ORD-2", 1, List.of(), LocalDateTime.now(), "", OrderPriority.NORMAL, BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> new Order(
                "ORD-3", 0, List.of(item), LocalDateTime.now(), "", OrderPriority.NORMAL, BigDecimal.TEN));
    }

    @Test
    void kitchenSnapshotIsImmutableAndLookupWorks() {
        KitchenTaskSnapshot task = new KitchenTaskSnapshot(
                "TASK-1", "ORD-1", 5, "Patates Kızartması", StationType.FRYER, ItemStatus.QUEUED, 6, 0, null);
        StationSnapshot fryer = new StationSnapshot(StationType.FRYER, true, 2, List.of(task), List.of(), 0, List.of());

        Map<StationType, StationSnapshot> mutableMap = new HashMap<>();
        mutableMap.put(StationType.FRYER, fryer);

        KitchenSnapshot snapshot = new KitchenSnapshot(LocalDateTime.now(), mutableMap, 0, 0);
        mutableMap.clear();

        assertTrue(snapshot.getStation(StationType.FRYER).isPresent());
        assertTrue(snapshot.getStation(StationType.GRILL).isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.stations().clear());
    }

    @Test
    void recoveryPlanApproveReturnsApprovedCopyWithoutMutatingOriginal() {
        PlannedTaskEntry entry = new PlannedTaskEntry("TASK-1", "ORD-1", 5, StationType.FRYER, 0, 5, 11);
        DisruptionScenario scenario = new DisruptionScenario(
                "FRYER-OUTAGE", "Fritöz kesintisi", StationType.FRYER, 5, 1.0, "Test");
        RecoveryPlan draft = new RecoveryPlan(
                "PLAN-1",
                0,
                scenario,
                "TableSync",
                "Masa bekleme farkını 4 dakika azaltır.",
                List.of("ORD-1"),
                List.of(entry),
                Map.of("ORD-1", 11),
                Map.of(5, 11),
                11.0,
                2,
                false
        );

        RecoveryPlan approved = draft.approve();

        assertFalse(draft.approved());
        assertTrue(approved.approved());
        assertEquals(draft.planId(), approved.planId());
    }
}
