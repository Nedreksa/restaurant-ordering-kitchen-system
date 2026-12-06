package com.restaurant.ordering;

import com.restaurant.common.KitchenService;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.Order;
import com.restaurant.common.OrderPriority;
import com.restaurant.common.OrderStatus;
import com.restaurant.common.RecoveryPlan;
import com.restaurant.common.StationType;
import com.restaurant.ordering.builder.InvalidOrderException;
import com.restaurant.ordering.cart.ShoppingCart;
import com.restaurant.ordering.cli.OrderingCliHandler;
import com.restaurant.ordering.decorator.ExtraCheeseDecorator;
import com.restaurant.ordering.menu.MenuCatalog;
import com.restaurant.ordering.service.InMemoryKitchenStub;
import com.restaurant.ordering.service.OrderingService;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderingServiceTest {

    /** Hand-written fake kitchen that records the orders handed to it. */
    private static final class RecordingKitchen implements KitchenService {
        final List<Order> received = new ArrayList<>();

        @Override
        public void submitOrder(Order order) {
            received.add(order);
        }

        @Override
        public Optional<OrderStatus> getOrderStatus(String orderId) {
            return Optional.of(OrderStatus.PREPARING);
        }

        @Override
        public KitchenSnapshot createSnapshot() {
            throw new UnsupportedOperationException();
        }

        @Override
        public void applyRecoveryPlan(RecoveryPlan plan) {
            throw new UnsupportedOperationException();
        }
    }

    private final MenuCatalog catalog = new MenuCatalog();

    @Test
    void confirmedOrderIsSubmittedExactlyOnceWithCorrectTotalAndStation() {
        RecordingKitchen kitchen = new RecordingKitchen();
        OrderingService service = new OrderingService(kitchen);
        ShoppingCart cart = new ShoppingCart();
        cart.addItem(new ExtraCheeseDecorator(catalog.findByName("Cheeseburger").orElseThrow()), 2, "");

        Order order = service.placeOrder(cart, 5, "not", OrderPriority.HIGH);

        assertEquals(1, kitchen.received.size());
        Order sent = kitchen.received.get(0);
        assertEquals(order, sent);
        assertEquals(new BigDecimal("360.00"), sent.totalPrice());
        assertEquals(StationType.GRILL, sent.items().get(0).stationType());
        assertTrue(cart.isEmpty());
        assertEquals(Optional.of(OrderStatus.PREPARING), service.getStatus(order.orderId()));
    }

    @Test
    void emptyCartIsNotSubmittedAndCartKeptOnFailure() {
        RecordingKitchen kitchen = new RecordingKitchen();
        OrderingService service = new OrderingService(kitchen);
        assertThrows(InvalidOrderException.class,
                () -> service.placeOrder(new ShoppingCart(), 1, "", OrderPriority.NORMAL));
        ShoppingCart cart = new ShoppingCart();
        cart.addItem(catalog.getItems().get(0), 1, "");
        assertThrows(InvalidOrderException.class, () -> service.placeOrder(cart, 0, "", OrderPriority.NORMAL));
        assertTrue(kitchen.received.isEmpty());
        assertTrue(!cart.isEmpty());
    }

    @Test
    void cliSurvivesBadInputAndPlacesOrder() {
        String script = String.join("\n",
                "abc", "9", "4",            // invalid choices, confirm with empty cart
                "2", "x", "99", "3", "0", "2", "", // text, out of range, item 3, no add-on, qty 2, empty note
                "4", "0", "7", "", "y",     // table 0 is invalid -> 7
                "5", "unknown", "0") + "\n";
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(buf, true, StandardCharsets.UTF_8);
        InMemoryKitchenStub stub = new InMemoryKitchenStub(null);

        new OrderingCliHandler(new BufferedReader(new StringReader(script)), out, catalog,
                new OrderingService(stub)).run();

        String text = buf.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Invalid choice"));
        assertTrue(text.contains("Cart is empty"));
        assertTrue(text.contains("Not a number"));
        assertEquals(1, stub.getSubmittedOrders().size());
        assertEquals(7, stub.getSubmittedOrders().get(0).tableNumber());
        assertEquals(OrderPriority.HIGH, stub.getSubmittedOrders().get(0).priority());
        assertTrue(text.contains("Order not found"));
    }
}
