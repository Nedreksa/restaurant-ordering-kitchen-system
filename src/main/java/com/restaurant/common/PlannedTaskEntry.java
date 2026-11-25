package com.restaurant.common;

import java.util.Objects;

/**
 * Kurtarma planı kapsamında yeniden sıralanan tekil bir mutfak görevinin zamanlama bilgisi.
 */
public record PlannedTaskEntry(
        String taskId,
        String orderId,
        int tableNumber,
        StationType stationType,
        int newQueuePosition,
        int estimatedStartMinute,
        int estimatedEndMinute
) {
    public PlannedTaskEntry {
        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("taskId boş olamaz.");
        }
        if (orderId == null || orderId.isBlank()) {
            throw new IllegalArgumentException("orderId boş olamaz.");
        }
        if (tableNumber <= 0) {
            throw new IllegalArgumentException("tableNumber pozitif olmalıdır.");
        }
        Objects.requireNonNull(stationType, "stationType null olamaz.");
        if (newQueuePosition < 0) {
            throw new IllegalArgumentException("newQueuePosition negatif olamaz.");
        }
        if (estimatedStartMinute < 0 || estimatedEndMinute < estimatedStartMinute) {
            throw new IllegalArgumentException("Tahmini başlangıç/bitiş dakikaları geçersiz.");
        }
    }
}
