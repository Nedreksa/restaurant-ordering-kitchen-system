package com.restaurant.kitchen.state;

import com.restaurant.common.ItemStatus;
import com.restaurant.common.OrderStatus;

/**
 * PREPARING: en az bir kalem başladı.
 * İzinler: kalem başlatma ve hazırlama; tüm kalemler READY olunca READY.
 * V1'de hazırlığa başlamış sipariş iptal edilemez.
 */
public final class PreparingState extends AbstractOrderState {

    public static final PreparingState INSTANCE = new PreparingState();

    private PreparingState() {
    }

    @Override
    public void itemStarted(ManagedOrder order, String itemId) {
        order.requireItemStatus(itemId, status(), ItemStatus.QUEUED, ItemStatus.DELAYED);
        order.setItemStatus(itemId, ItemStatus.IN_PROGRESS);
    }

    @Override
    public void itemReady(ManagedOrder order, String itemId) {
        order.requireItemStatus(itemId, status(), ItemStatus.IN_PROGRESS);
        order.setItemStatus(itemId, ItemStatus.READY);
        if (order.allItemsReady()) {
            markReady(order);
        }
    }

    @Override
    public void markReady(ManagedOrder order) {
        if (!order.allItemsReady()) {
            throw reject(order, "hazır işaretleme", "Tüm kalemler henüz hazır değil.");
        }
        order.transitionTo(ReadyState.INSTANCE, "Tüm kalemler hazır");
    }

    @Override
    public OrderStatus status() {
        return OrderStatus.PREPARING;
    }

    @Override
    public String description() {
        return "Sipariş hazırlanıyor.";
    }
}
