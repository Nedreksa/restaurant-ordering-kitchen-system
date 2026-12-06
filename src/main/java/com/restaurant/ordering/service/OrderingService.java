package com.restaurant.ordering.service;

import com.restaurant.common.KitchenService;
import com.restaurant.common.Order;
import com.restaurant.common.OrderPriority;
import com.restaurant.common.OrderStatus;
import com.restaurant.ordering.cart.ShoppingCart;

import java.util.Objects;
import java.util.Optional;

/**
 * Order confirmation service. Depends only on the {@link KitchenService} interface (constructor
 * injection); it knows nothing about the kitchen internals and never changes order state,
 * it only reads it.
 */
public final class OrderingService {

    private final KitchenService kitchen;

    /** @param kitchen kitchen contract (real or stub) */
    public OrderingService(KitchenService kitchen) {
        this.kitchen = Objects.requireNonNull(kitchen, "KitchenService must not be null.");
    }

    /**
     * Converts the cart into an order and hands it to the kitchen. The cart is cleared only if the
     * hand-over succeeds; on failure the cart is kept.
     */
    public Order placeOrder(ShoppingCart cart, int tableNumber, String notes, OrderPriority priority) {
        Order order = cart.toOrder(tableNumber, notes, priority);
        kitchen.submitOrder(order);
        cart.clear();
        return order;
    }

    /** Submits a ready-made order (e.g. from OrderDirector) directly to the kitchen. */
    public void submit(Order order) {
        kitchen.submitOrder(order);
    }

    /** Reads the current order status managed by the kitchen. */
    public Optional<OrderStatus> getStatus(String orderId) {
        return kitchen.getOrderStatus(orderId);
    }
}
