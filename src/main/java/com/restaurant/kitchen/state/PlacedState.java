package com.restaurant.kitchen.state;

import com.restaurant.common.ItemStatus;
import com.restaurant.common.OrderStatus;

/**
 * PLACED: sipariş kabul edildi, hiçbir kalem başlamadı.
 * İzinler: ilk kalem başlayınca PREPARING veya iptal.
 */
public final class PlacedState extends AbstractOrderState {

    /** Durum nesneleri alan taşımadığı için tek örnek paylaşılır. */
    public static final PlacedState INSTANCE = new PlacedState();

    private PlacedState() {
    }

    @Override
    public void itemStarted(ManagedOrder order, String itemId) {
        order.requireItemStatus(itemId, status(), ItemStatus.QUEUED, ItemStatus.DELAYED);
        order.setItemStatus(itemId, ItemStatus.IN_PROGRESS);
        startPreparation(order);
    }

    @Override
    public void startPreparation(ManagedOrder order) {
        if (!order.hasStartedItem()) {
            throw reject(order, "starting preparation", "No item has started at a station yet.");
        }
        order.transitionTo(PreparingState.INSTANCE, "First item started preparing");
    }

    @Override
    public void cancel(ManagedOrder order) {
        order.transitionTo(CancelledState.INSTANCE, "Order cancelled");
    }

    @Override
    public OrderStatus status() {
        return OrderStatus.PLACED;
    }

    @Override
    public String description() {
        return "Order received, preparation not started.";
    }
}
