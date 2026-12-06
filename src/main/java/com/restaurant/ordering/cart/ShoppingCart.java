package com.restaurant.ordering.cart;

import com.restaurant.common.MenuItem;
import com.restaurant.common.Order;
import com.restaurant.common.OrderPriority;
import com.restaurant.ordering.builder.InvalidOrderException;
import com.restaurant.ordering.builder.OrderBuilder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * The cart a customer edits before finalizing an order. On confirmation its content is converted
 * into a permanent, immutable {@link Order} through {@link OrderBuilder}.
 * This class holds business logic only; input/output lives in the CLI layer.
 */
public final class ShoppingCart {

    private final List<CartLine> lines = new ArrayList<>();

    /**
     * Adds an item.
     *
     * @throws InvalidOrderException if the quantity is below 1 or the item is null
     */
    public void addItem(MenuItem item, int quantity, String notes) {
        if (item == null) {
            throw new InvalidOrderException("An item must be selected.");
        }
        requireQuantity(quantity);
        lines.add(new CartLine(item, quantity, notes == null ? "" : notes.strip()));
    }

    /** Removes the line at the given 0-based index. */
    public void removeItem(int index) {
        checkIndex(index);
        lines.remove(index);
    }

    /** Updates the quantity of the line at the given 0-based index. */
    public void updateQuantity(int index, int quantity) {
        checkIndex(index);
        requireQuantity(quantity);
        CartLine old = lines.get(index);
        lines.set(index, new CartLine(old.menuItem(), quantity, old.notes()));
    }

    /** Unmodifiable copy of the lines. */
    public List<CartLine> getLines() {
        return List.copyOf(lines);
    }

    /** Whether the cart is empty. */
    public boolean isEmpty() {
        return lines.isEmpty();
    }

    /** Cart total. */
    public BigDecimal total() {
        return lines.stream()
                .map(l -> l.menuItem().getPrice().multiply(BigDecimal.valueOf(l.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Empties the cart. */
    public void clear() {
        lines.clear();
    }

    /**
     * Converts the cart into an order via {@link OrderBuilder}; does not clear the cart.
     *
     * @throws InvalidOrderException if the cart is empty or the table number is invalid
     */
    public Order toOrder(int tableNumber, String orderNotes, OrderPriority priority) {
        OrderBuilder builder = new OrderBuilder().tableNumber(tableNumber)
                .orderNotes(orderNotes).priority(priority);
        for (CartLine line : lines) {
            builder.addItem(line.menuItem(), line.quantity(), line.notes());
        }
        return builder.build();
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= lines.size()) {
            throw new InvalidOrderException("Invalid cart line: " + (index + 1));
        }
    }

    private static void requireQuantity(int quantity) {
        if (quantity < 1) {
            throw new InvalidOrderException("Quantity must be at least 1: " + quantity);
        }
    }
}
