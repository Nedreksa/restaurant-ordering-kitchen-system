package com.restaurant.kitchen.state;

/**
 * Tüm aksiyonları varsayılan olarak reddeden taban durum.
 * Somut durumlar yalnızca izin verdikleri aksiyonları ezer; böylece izinler
 * merkezi bir switch yerine her durum sınıfında toplanır.
 */
abstract class AbstractOrderState implements OrderState {

    @Override
    public void startPreparation(ManagedOrder order) {
        throw reject(order, "hazırlamaya başlama");
    }

    @Override
    public void markReady(ManagedOrder order) {
        throw reject(order, "hazır işaretleme");
    }

    @Override
    public void deliver(ManagedOrder order) {
        throw reject(order, "teslim etme");
    }

    @Override
    public void cancel(ManagedOrder order) {
        throw reject(order, "iptal etme");
    }

    @Override
    public void itemStarted(ManagedOrder order, String itemId) {
        throw reject(order, "kalem başlatma");
    }

    @Override
    public void itemReady(ManagedOrder order, String itemId) {
        throw reject(order, "kalemi hazır işaretleme");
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
