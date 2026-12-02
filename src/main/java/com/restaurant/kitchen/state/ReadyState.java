package com.restaurant.kitchen.state;

import com.restaurant.common.OrderStatus;

/**
 * READY: tüm kalemler hazır. Tek izin: teslim (DELIVERED).
 */
public final class ReadyState extends AbstractOrderState {

    public static final ReadyState INSTANCE = new ReadyState();

    private ReadyState() {
    }

    @Override
    public void deliver(ManagedOrder order) {
        order.transitionTo(DeliveredState.INSTANCE, "Sipariş teslim edildi");
    }

    @Override
    public OrderStatus status() {
        return OrderStatus.READY;
    }

    @Override
    public String description() {
        return "Sipariş hazır, teslim bekliyor.";
    }
}
