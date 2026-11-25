package com.restaurant.common;

import java.util.Objects;

/**
 * Bir istasyon kuyruğundaki tekil görevin salt-okunur anlık görüntüsü.
 */
public record KitchenTaskSnapshot(
        String taskId,
        String orderId,
        int tableNumber,
        String itemName,
        StationType stationType,
        ItemStatus status,
        int remainingMinutes,
        int queuePosition
) {
    public KitchenTaskSnapshot {
        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("taskId boş olamaz.");
        }
        if (orderId == null || orderId.isBlank()) {
            throw new IllegalArgumentException("orderId boş olamaz.");
        }
        if (tableNumber <= 0) {
            throw new IllegalArgumentException("tableNumber pozitif olmalıdır.");
        }
        if (itemName == null || itemName.isBlank()) {
            throw new IllegalArgumentException("itemName boş olamaz.");
        }
        Objects.requireNonNull(stationType, "stationType null olamaz.");
        Objects.requireNonNull(status, "status null olamaz.");
        if (remainingMinutes < 0) {
            throw new IllegalArgumentException("remainingMinutes negatif olamaz.");
        }
        if (queuePosition < 0) {
            throw new IllegalArgumentException("queuePosition negatif olamaz.");
        }
    }
}
