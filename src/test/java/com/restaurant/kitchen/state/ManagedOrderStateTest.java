package com.restaurant.kitchen.state;

import com.restaurant.common.ItemStatus;
import com.restaurant.common.KitchenErrorCode;
import com.restaurant.common.KitchenOperationException;
import com.restaurant.common.MenuItem;
import com.restaurant.common.Order;
import com.restaurant.common.OrderItem;
import com.restaurant.common.OrderPriority;
import com.restaurant.common.OrderStatus;
import com.restaurant.common.StationType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.restaurant.common.OrderStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class ManagedOrderStateTest {

    @Test
    void newOrderStartsPlacedWithQueuedItemsAndEmptyHistory() {
        ManagedOrder order = new ManagedOrder(order("ORD-1", "F1", "G1"));

        assertEquals(PLACED, order.status());
        assertEquals(ItemStatus.QUEUED, order.itemStatus("F1"));
        assertTrue(order.history().isEmpty());
        assertFalse(order.isTerminal());
    }

    @Test
    void normalLifecyclePlacedPreparingReadyDelivered() {
        AtomicInteger minute = new AtomicInteger(0);
        ManagedOrder order = new ManagedOrder(order("ORD-1", "F1"), minute::get);

        minute.set(2);
        order.itemStarted("F1");
        assertEquals(PREPARING, order.status());

        minute.set(8);
        order.itemReady("F1");
        assertEquals(READY, order.status());

        minute.set(10);
        order.deliver();
        assertEquals(DELIVERED, order.status());
        assertTrue(order.isTerminal());

        List<OrderTransition> history = order.history();
        assertEquals(List.of(PLACED, PREPARING, READY), history.stream().map(OrderTransition::from).toList());
        assertEquals(List.of(PREPARING, READY, DELIVERED), history.stream().map(OrderTransition::to).toList());
        assertEquals(List.of(2, 8, 10), history.stream().map(OrderTransition::atMinute).toList());
    }

    @Test
    void placedOrderCanBeCancelled() {
        ManagedOrder order = new ManagedOrder(order("ORD-1", "F1"));

        order.cancel();

        assertEquals(CANCELLED, order.status());
        assertTrue(order.isTerminal());
        assertEquals(1, order.history().size());
    }

    @Test
    void multiStationOrderBecomesReadyOnlyWhenLastItemIsReady() {
        ManagedOrder order = new ManagedOrder(order("ORD-1", "F1", "G1", "C1"));

        order.itemStarted("G1");
        assertEquals(PREPARING, order.status());
        order.itemStarted("F1");
        order.itemReady("G1");
        order.itemReady("F1");
        assertEquals(PREPARING, order.status(), "Son kalem hazır olmadan sipariş READY olmamalı.");

        order.itemStarted("C1");
        order.itemReady("C1");
        assertEquals(READY, order.status());
        assertEquals(2, order.history().size(), "Yalnızca PLACED->PREPARING ve PREPARING->READY kaydedilir.");
    }

    @Test
    void delayedItemCanStart() {
        ManagedOrder order = new ManagedOrder(order("ORD-1", "F1"));
        order.setItemStatus("F1", ItemStatus.DELAYED);

        order.itemStarted("F1");

        assertEquals(ItemStatus.IN_PROGRESS, order.itemStatus("F1"));
        assertEquals(PREPARING, order.status());
    }

    @Test
    void invalidTransitionsFromPlacedAreRejected() {
        ManagedOrder order = new ManagedOrder(order("ORD-1", "F1"));

        assertRejectedWithoutChange(order, order::deliver);
        assertRejectedWithoutChange(order, order::markReady);
        assertRejectedWithoutChange(order, order::startPreparation);
        assertRejectedWithoutChange(order, () -> order.itemReady("F1"));
    }

    @Test
    void invalidTransitionsFromPreparingAreRejected() {
        ManagedOrder order = new ManagedOrder(order("ORD-1", "F1", "G1"));
        order.itemStarted("F1");

        assertRejectedWithoutChange(order, order::cancel);
        assertRejectedWithoutChange(order, order::deliver);
        assertRejectedWithoutChange(order, order::markReady);
        assertRejectedWithoutChange(order, () -> order.itemStarted("F1"));
        assertRejectedWithoutChange(order, () -> order.itemReady("G1"));
    }

    @Test
    void invalidTransitionsFromReadyAreRejected() {
        ManagedOrder order = readyOrder();

        assertRejectedWithoutChange(order, order::cancel);
        assertRejectedWithoutChange(order, order::markReady);
        assertRejectedWithoutChange(order, order::startPreparation);
        assertRejectedWithoutChange(order, () -> order.itemStarted("F1"));
    }

    @Test
    void terminalStatesRejectEveryAction() {
        ManagedOrder delivered = readyOrder();
        delivered.deliver();
        ManagedOrder cancelled = new ManagedOrder(order("ORD-2", "F1"));
        cancelled.cancel();

        for (ManagedOrder order : List.of(delivered, cancelled)) {
            assertRejectedWithoutChange(order, order::cancel);
            assertRejectedWithoutChange(order, order::deliver);
            assertRejectedWithoutChange(order, order::markReady);
            assertRejectedWithoutChange(order, order::startPreparation);
            assertRejectedWithoutChange(order, () -> order.itemStarted("F1"));
            assertRejectedWithoutChange(order, () -> order.itemReady("F1"));
        }
    }

    @Test
    void rejectionCarriesInvalidTransitionCodeAndCurrentStatus() {
        ManagedOrder order = new ManagedOrder(order("ORD-1", "F1"));

        var exception = assertThrows(InvalidOrderStateTransitionException.class, order::deliver);

        assertEquals(KitchenErrorCode.INVALID_TRANSITION, exception.getErrorCode());
        assertEquals(PLACED, exception.getCurrentStatus());
        assertEquals("ORD-1", exception.getOrderId());
        assertTrue(exception.getMessage().contains("PLACED"));
    }

    @Test
    void unknownItemIsRejectedWithUnknownTaskCode() {
        ManagedOrder order = new ManagedOrder(order("ORD-1", "F1"));

        var exception = assertThrows(KitchenOperationException.class, () -> order.itemStarted("X9"));

        assertEquals(KitchenErrorCode.UNKNOWN_TASK, exception.getErrorCode());
        assertEquals(PLACED, order.status());
    }

    @Test
    void exposedCollectionsCannotChangeTheContext() {
        ManagedOrder order = new ManagedOrder(order("ORD-1", "F1"));
        order.itemStarted("F1");

        assertThrows(UnsupportedOperationException.class, () -> order.history().clear());
        assertThrows(UnsupportedOperationException.class,
                () -> order.itemStatuses().put("F1", ItemStatus.READY));
        assertEquals(ItemStatus.IN_PROGRESS, order.itemStatus("F1"));
    }

    // ---- yardımcılar ----

    private static void assertRejectedWithoutChange(ManagedOrder order, Executable action) {
        OrderStatus before = order.status();
        var itemsBefore = order.itemStatuses();
        int historyBefore = order.history().size();

        assertThrows(InvalidOrderStateTransitionException.class, action);

        assertEquals(before, order.status());
        assertEquals(itemsBefore, order.itemStatuses());
        assertEquals(historyBefore, order.history().size());
    }

    private static ManagedOrder readyOrder() {
        ManagedOrder order = new ManagedOrder(order("ORD-1", "F1"));
        order.itemStarted("F1");
        order.itemReady("F1");
        return order;
    }

    private static Order order(String orderId, String... itemIds) {
        List<OrderItem> items = new java.util.ArrayList<>();
        for (String itemId : itemIds) {
            StationType station = switch (itemId.charAt(0)) {
                case 'F' -> StationType.FRYER;
                case 'G' -> StationType.GRILL;
                default -> StationType.COLD_PREP;
            };
            items.add(new OrderItem(itemId, menuItem(itemId, station), 1, "", 5, station));
        }
        return new Order(orderId, 1, items, LocalDateTime.of(2026, 12, 2, 12, 0), "",
                OrderPriority.NORMAL, new BigDecimal("100.00"));
    }

    private static MenuItem menuItem(String name, StationType station) {
        return new MenuItem() {
            @Override public String getName() { return "Ürün " + name; }
            @Override public String getDescription() { return ""; }
            @Override public BigDecimal getPrice() { return new BigDecimal("100.00"); }
            @Override public int getPrepTimeMinutes() { return 5; }
            @Override public StationType getStationType() { return station; }
            @Override public List<String> getAddOns() { return List.of(); }
        };
    }
}
