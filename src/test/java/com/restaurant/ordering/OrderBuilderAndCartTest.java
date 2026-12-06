package com.restaurant.ordering;

import com.restaurant.common.MenuItem;
import com.restaurant.common.Order;
import com.restaurant.common.OrderPriority;
import com.restaurant.common.StationType;
import com.restaurant.ordering.builder.InvalidOrderException;
import com.restaurant.ordering.builder.OrderBuilder;
import com.restaurant.ordering.builder.OrderDirector;
import com.restaurant.ordering.cart.ShoppingCart;
import com.restaurant.ordering.decorator.ExtraCheeseDecorator;
import com.restaurant.ordering.menu.BaseMenuItem;
import com.restaurant.ordering.menu.MenuCatalog;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderBuilderAndCartTest {

    private MenuItem fries() {
        return new BaseMenuItem("Fries", "", new BigDecimal("50.00"), 6, StationType.FRYER);
    }

    @Test
    void buildsOrderWithTotalIdsAndDefaults() {
        Order order = new OrderBuilder().tableNumber(4)
                .addItem(new ExtraCheeseDecorator(fries()), 2, "light salt")
                .addItem(fries(), 1)
                .build();
        assertEquals(new BigDecimal("180.00"), order.totalPrice());
        assertEquals(OrderPriority.NORMAL, order.priority());
        assertEquals(2, order.items().size());
        assertEquals(14, order.items().get(0).totalPrepTimeMinutes()); // (6 + 1 cheese) x 2
        assertEquals(6, order.items().get(1).totalPrepTimeMinutes());
        assertEquals(StationType.FRYER, order.items().get(0).stationType());
        assertEquals("light salt", order.items().get(0).itemNotes());
        assertTrue(!order.orderId().isBlank());
        assertTrue(!order.items().get(0).itemId().equals(order.items().get(1).itemId()));
    }

    @Test
    void invalidStateIsRejected() {
        assertThrows(InvalidOrderException.class, () -> new OrderBuilder().tableNumber(1).build());
        assertThrows(InvalidOrderException.class,
                () -> new OrderBuilder().tableNumber(0).addItem(fries(), 1).build());
        assertThrows(InvalidOrderException.class,
                () -> new OrderBuilder().tableNumber(-3).addItem(fries(), 1).build());
        assertThrows(InvalidOrderException.class,
                () -> new OrderBuilder().tableNumber(1).addItem(fries(), 0).build());
        assertThrows(InvalidOrderException.class,
                () -> new OrderBuilder().tableNumber(1).addItem(fries(), -2).build());
    }

    @Test
    void orderCannotBeModifiedFromOutside() {
        Order order = new OrderBuilder().tableNumber(1).addItem(fries(), 1).build();
        assertThrows(UnsupportedOperationException.class, () -> order.items().clear());
    }

    @Test
    void cartAddUpdateRemoveAndTotal() {
        ShoppingCart cart = new ShoppingCart();
        assertTrue(cart.isEmpty());
        cart.addItem(fries(), 1, null);
        cart.addItem(fries(), 2, "x");
        cart.updateQuantity(0, 3);
        assertEquals(new BigDecimal("250.00"), cart.total());
        cart.removeItem(1);
        assertEquals(1, cart.getLines().size());
        assertThrows(InvalidOrderException.class, () -> cart.removeItem(5));
        assertThrows(InvalidOrderException.class, () -> cart.updateQuantity(0, 0));
        assertThrows(InvalidOrderException.class, () -> cart.addItem(fries(), -1, ""));
    }

    @Test
    void emptyCartCannotBecomeOrder() {
        assertThrows(InvalidOrderException.class,
                () -> new ShoppingCart().toOrder(1, "", OrderPriority.NORMAL));
    }

    @Test
    void directorProducesMultiStationDemoOrders() {
        var orders = new OrderDirector(new MenuCatalog()).demoOrders();
        assertTrue(orders.size() >= 3);
        Set<StationType> stations = orders.stream().flatMap(o -> o.items().stream())
                .map(i -> i.stationType()).collect(Collectors.toCollection(() -> EnumSet.noneOf(StationType.class)));
        assertTrue(stations.containsAll(Set.of(StationType.FRYER, StationType.GRILL, StationType.COLD_PREP)));
    }
}
