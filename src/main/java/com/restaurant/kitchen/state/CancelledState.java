package com.restaurant.kitchen.state;

import com.restaurant.common.OrderStatus;

/**
 * CANCELLED: son durum; hiçbir ileri veya geri geçişe izin vermez.
 */
public final class CancelledState extends AbstractOrderState {

    public static final CancelledState INSTANCE = new CancelledState();

    private CancelledState() {
    }

    @Override
    public OrderStatus status() {
        return OrderStatus.CANCELLED;
    }

    @Override
    public String description() {
        return "Order cancelled; final state.";
    }

    @Override
    public boolean isTerminal() {
        return true;
    }
}
