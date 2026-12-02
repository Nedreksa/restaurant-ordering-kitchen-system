package com.restaurant.kitchen.state;

import com.restaurant.common.OrderStatus;

/**
 * DELIVERED: son durum; hiçbir ileri veya geri geçişe izin vermez.
 */
public final class DeliveredState extends AbstractOrderState {

    public static final DeliveredState INSTANCE = new DeliveredState();

    private DeliveredState() {
    }

    @Override
    public OrderStatus status() {
        return OrderStatus.DELIVERED;
    }

    @Override
    public String description() {
        return "Sipariş teslim edildi; son durum.";
    }

    @Override
    public boolean isTerminal() {
        return true;
    }
}
