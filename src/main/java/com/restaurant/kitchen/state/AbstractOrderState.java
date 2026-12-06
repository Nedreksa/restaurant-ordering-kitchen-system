package com.restaurant.kitchen.state;

/**
 * Tüm aksiyonları varsayılan olarak reddeden taban durum.
 * Somut durumlar yalnızca izin verdikleri aksiyonları ezer; böylece izinler
 * merkezi bir switch yerine her durum sınıfında toplanır.
 */
abstract class AbstractOrderState implements OrderState {

    @Override
    public void startPreparation(ManagedOrder order) {
        throw reject(order, "starting preparation");
    }

    @Override
    public void markReady(ManagedOrder order) {
        throw reject(order, "marking ready");
    }

    @Override
    public void deliver(ManagedOrder order) {
        throw reject(order, "delivering");
    }

    @Override
    public void cancel(ManagedOrder order) {
        throw reject(order, "cancelling");
    }

    @Override
    public void itemStarted(ManagedOrder order, String itemId) {
        throw reject(order, "starting an item");
    }

    @Override
    public void itemReady(ManagedOrder order, String itemId) {
        throw reject(order, "marking an item ready");
    }

    @Override
    public String toString() {
        return status().name();
    }

    protected InvalidOrderStateTransitionException reject(ManagedOrder order, String action) {
        return reject(order, action, description());
    }

    protected InvalidOrderStateTransitionException reject(ManagedOrder order, String action, String reason) {
        return new InvalidOrderStateTransitionException(order.orderId(), status(), action, reason);
    }
}
