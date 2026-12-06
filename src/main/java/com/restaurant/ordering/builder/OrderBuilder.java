package com.restaurant.ordering.builder;

import com.restaurant.common.MenuItem;
import com.restaurant.common.Order;
import com.restaurant.common.OrderItem;
import com.restaurant.common.OrderPriority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * <b>Builder</b> role of the Builder pattern ({@link Order} is the product). Assembles an order
 * with optional fields step by step through a fluent API and prevents incomplete or invalid
 * {@link Order} objects from being created. Id generation, the timestamp and the total are all
 * centralized in {@link #build()}.
 */
public final class OrderBuilder {

    private record PendingItem(MenuItem menuItem, int quantity, String notes) { }

    private int tableNumber;
    private final List<PendingItem> pending = new ArrayList<>();
    private String orderNotes = "";
    private OrderPriority priority = OrderPriority.NORMAL;

    /** Sets the table number. */
    public OrderBuilder tableNumber(int tableNumber) {
        this.tableNumber = tableNumber;
        return this;
    }

    /** Adds a line without a note. */
    public OrderBuilder addItem(MenuItem menuItem, int quantity) {
        return addItem(menuItem, quantity, "");
    }

    /** Adds a line; its note is carried to the kitchen as the item note. */
    public OrderBuilder addItem(MenuItem menuItem, int quantity, String itemNotes) {
        if (menuItem == null) {
            throw new InvalidOrderException("An item must be selected for the line.");
        }
        pending.add(new PendingItem(menuItem, quantity, itemNotes));
        return this;
    }

    /** Sets the general order note. */
    public OrderBuilder orderNotes(String notes) {
        this.orderNotes = notes == null ? "" : notes;
        return this;
    }

    /** Sets the priority level. */
    public OrderBuilder priority(OrderPriority priority) {
        if (priority == null) {
            throw new InvalidOrderException("Priority must not be null.");
        }
        this.priority = priority;
        return this;
    }

    /**
     * Validates the business rules and produces an immutable {@link Order}.
     *
     * @throws InvalidOrderException if the table number is not positive, there are no lines,
     *                               or a quantity is less than 1
     */
    public Order build() {
        if (tableNumber <= 0) {
            throw new InvalidOrderException("Table number must be positive: " + tableNumber);
        }
        if (pending.isEmpty()) {
            throw new InvalidOrderException("An order must contain at least one item.");
        }
        List<OrderItem> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (PendingItem p : pending) {
            if (p.quantity() < 1) {
                throw new InvalidOrderException(
                        "Quantity must be at least 1 (" + p.menuItem().getName() + "): " + p.quantity());
            }
            // One order line is a serial preparation batch: unit time x quantity (see PROJECT_GUIDE).
            int lineMinutes = Math.multiplyExact(p.menuItem().getPrepTimeMinutes(), p.quantity());
            items.add(new OrderItem(UUID.randomUUID().toString(), p.menuItem(), p.quantity(), p.notes(),
                    lineMinutes, p.menuItem().getStationType()));
            total = total.add(p.menuItem().getPrice().multiply(BigDecimal.valueOf(p.quantity())));
        }
        return new Order(UUID.randomUUID().toString(), tableNumber, items, LocalDateTime.now(),
                orderNotes, priority, total);
    }
}
