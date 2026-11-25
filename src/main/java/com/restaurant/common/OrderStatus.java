package com.restaurant.common;

/**
 * Bir siparişin mutfaktaki yaşam döngüsü durumlarını tanımlar.
 */
public enum OrderStatus {
    PLACED,
    PREPARING,
    READY,
    DELIVERED,
    CANCELLED
}
