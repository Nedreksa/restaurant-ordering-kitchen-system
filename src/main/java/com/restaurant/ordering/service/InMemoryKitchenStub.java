package com.restaurant.ordering.service;

import com.restaurant.common.KitchenErrorCode;
import com.restaurant.common.KitchenOperationException;
import com.restaurant.common.KitchenService;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.Order;
import com.restaurant.common.OrderStatus;
import com.restaurant.common.RecoveryPlan;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Temporary kitchen for isolated development demos and tests only. Keeps submitted orders in
 * memory and (optionally) prints a summary to the console. The application composition uses the
 * real {@code KitchenFacade} implementation instead.
 */
public final class InMemoryKitchenStub implements KitchenService {

    private final Map<String, Order> orders = new HashMap<>();
    private final List<Order> submitted = new ArrayList<>();
    private final PrintStream out;

    /** @param out stream to print summaries to; null for silent operation */
    public InMemoryKitchenStub(PrintStream out) {
        this.out = out;
    }

    @Override
    public void submitOrder(Order order) {
        if (orders.containsKey(order.orderId())) {
            throw new KitchenOperationException(KitchenErrorCode.DUPLICATE_ORDER,
                    "This order was already submitted: " + order.orderId());
        }
        orders.put(order.orderId(), order);
        submitted.add(order);
        if (out != null) {
            out.println("[STUB KITCHEN] Order received: " + order.orderId() + " | Table " + order.tableNumber()
                    + " | " + order.items().size() + " items | Total " + order.totalPrice());
            order.items().forEach(i -> out.println("   - " + i.quantity() + "x " + i.menuItem().getName()
                    + " -> " + i.stationType() + " (" + i.totalPrepTimeMinutes() + " min)"));
        }
    }

    @Override
    public Optional<OrderStatus> getOrderStatus(String orderId) {
        return orders.containsKey(orderId) ? Optional.of(OrderStatus.PLACED) : Optional.empty();
    }

    /** Copy of the orders received so far (for tests). */
    public List<Order> getSubmittedOrders() {
        return List.copyOf(submitted);
    }

    @Override
    public KitchenSnapshot createSnapshot() {
        throw new UnsupportedOperationException("The stub kitchen does not support snapshots.");
    }

    @Override
    public void applyRecoveryPlan(RecoveryPlan plan) {
        throw new UnsupportedOperationException("The stub kitchen does not support recovery plans.");
    }
}
