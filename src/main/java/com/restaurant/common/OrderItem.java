package com.restaurant.common;

import java.util.Objects;

/**
 * Bir siparişteki tekil ürün kalemini temsil eden değişmez (immutable) veri modeli.
 */
public record OrderItem(
        String itemId,
        MenuItem menuItem,
        int quantity,
        String itemNotes,
        int totalPrepTimeMinutes,
        StationType stationType
) {
    public OrderItem {
        if (itemId == null || itemId.isBlank()) {
            throw new IllegalArgumentException("itemId boş olamaz.");
        }
        Objects.requireNonNull(menuItem, "menuItem null olamaz.");
        if (quantity < 1) {
            throw new IllegalArgumentException("quantity en az 1 olmalıdır.");
        }
        if (totalPrepTimeMinutes <= 0) {
            throw new IllegalArgumentException("totalPrepTimeMinutes sıfırdan büyük olmalıdır.");
        }
        Objects.requireNonNull(stationType, "stationType null olamaz.");
        itemNotes = (itemNotes == null) ? "" : itemNotes.trim();
    }
}
