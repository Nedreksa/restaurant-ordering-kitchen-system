package com.restaurant.common;

import java.util.Objects;

/**
 * Immutable preparation task. readyAtMinute is an absolute logical minute only
 * for READY tasks. IN_PROGRESS with zero remaining awaits a completion command.
 */
public record KitchenTaskSnapshot(
        String taskId,
        String orderId,
        int tableNumber,
        String itemName,
        StationType stationType,
        ItemStatus status,
        int remainingMinutes,
        int queuePosition,
        Integer readyAtMinute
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
        taskId = taskId.trim();
        orderId = orderId.trim();
        itemName = itemName.trim();
        Objects.requireNonNull(stationType, "stationType null olamaz.");
        Objects.requireNonNull(status, "status null olamaz.");
        if (remainingMinutes < 0) {
            throw new IllegalArgumentException("remainingMinutes negatif olamaz.");
        }
        if (queuePosition < 0) {
            throw new IllegalArgumentException("queuePosition negatif olamaz.");
        }
        if (status == ItemStatus.READY) {
            if (remainingMinutes != 0 || readyAtMinute == null || readyAtMinute < 0) {
                throw new IllegalArgumentException("READY görevde kalan süre 0 ve hazır olma dakikası geçerli olmalıdır.");
            }
        } else {
            if (readyAtMinute != null) {
                throw new IllegalArgumentException("Hazır olmayan görevin hazır olma zamanı bulunamaz.");
            }
            if (status != ItemStatus.IN_PROGRESS && remainingMinutes == 0) {
                throw new IllegalArgumentException("Bekleyen görevin kalan hazırlık süresi pozitif olmalıdır.");
            }
        }
    }
}
