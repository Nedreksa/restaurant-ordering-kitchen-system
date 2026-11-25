package com.restaurant.common;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Doğrulanmış ve dışarıdan değiştirilemeyen (immutable) müşteri siparişi modeli.
 */
public record Order(
        String orderId,
        int tableNumber,
        List<OrderItem> items,
        LocalDateTime createdAt,
        String orderNotes,
        OrderPriority priority,
        BigDecimal totalPrice
) {
    public Order {
        if (orderId == null || orderId.isBlank()) {
            throw new IllegalArgumentException("orderId boş olamaz.");
        }
        if (tableNumber <= 0) {
            throw new IllegalArgumentException("tableNumber pozitif olmalıdır.");
        }
        Objects.requireNonNull(items, "items null olamaz.");
        if (items.isEmpty()) {
            throw new IllegalArgumentException("Sipariş en az bir kalem içermelidir.");
        }
        items = List.copyOf(items);
        Objects.requireNonNull(createdAt, "createdAt null olamaz.");
        orderNotes = (orderNotes == null) ? "" : orderNotes.trim();
        Objects.requireNonNull(priority, "priority null olamaz.");
        Objects.requireNonNull(totalPrice, "totalPrice null olamaz.");
        if (totalPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("totalPrice negatif olamaz.");
        }
    }
}
