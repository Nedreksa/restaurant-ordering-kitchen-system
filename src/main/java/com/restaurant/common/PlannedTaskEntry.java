package com.restaurant.common;

import java.util.Objects;

/**
 * Snapshot anına göre göreli zamanlarla, kurtarma planında yeniden sıralanan
 * tek bir bekleyen mutfak görevinin zamanlaması.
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
        taskId = required(taskId, "taskId");
        orderId = required(orderId, "orderId");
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

    private static String required(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " boş olamaz.");
        }
        return value.strip();
    }
}
