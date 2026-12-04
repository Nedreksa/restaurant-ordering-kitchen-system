package com.restaurant.kitchen.command;

import com.restaurant.kitchen.service.KitchenFacade;

import java.util.Objects;

/** Hiçbir görevi başlamamış siparişi iptal eder (CANCELLED). */
public final class CancelOrderCommand implements KitchenCommand {

    private final KitchenFacade kitchen;
    private final String orderId;

    public CancelOrderCommand(KitchenFacade kitchen, String orderId) {
        this.kitchen = Objects.requireNonNull(kitchen, "kitchen null olamaz.");
        this.orderId = orderId;
    }

    @Override
    public String execute() {
        kitchen.cancelOrder(orderId);
        return "Sipariş " + orderId + " iptal edildi.";
    }

    @Override
    public String description() {
        return "Siparişi iptal et: " + orderId;
    }
}
