package com.restaurant.kitchen.state;

import com.restaurant.common.OrderStatus;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Başarılı bir sipariş durum geçişinin değişmez kaydı.
 *
 * @param from       önceki durum
 * @param to         yeni durum
 * @param atMinute   geçişin mantıksal dakikası (simulatedMinute)
 * @param recordedAt yalnızca gösterim amaçlı duvar saati
 * @param reason     geçişin kısa açıklaması
 */
public record OrderTransition(OrderStatus from, OrderStatus to, int atMinute,
                              LocalDateTime recordedAt, String reason) {
    public OrderTransition {
        Objects.requireNonNull(from, "from null olamaz.");
        Objects.requireNonNull(to, "to null olamaz.");
        Objects.requireNonNull(recordedAt, "recordedAt null olamaz.");
        if (atMinute < 0) {
            throw new IllegalArgumentException("atMinute negatif olamaz.");
        }
        reason = (reason == null) ? "" : reason.strip();
    }
}
