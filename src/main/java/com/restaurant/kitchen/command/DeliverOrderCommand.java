package com.restaurant.kitchen.command;

import com.restaurant.kitchen.service.KitchenFacade;

import java.util.Objects;

/** Tüm kalemleri hazır olan siparişi teslim eder (DELIVERED). */
public final class DeliverOrderCommand implements KitchenCommand {

    private final KitchenFacade kitchen;
    private final String orderId;

    public DeliverOrderCommand(KitchenFacade kitchen, String orderId) {
        this.kitchen = Objects.requireNonNull(kitchen, "kitchen null olamaz.");
        this.orderId = orderId;
    }

    @Override
    public String execute() {
        kitchen.deliverOrder(orderId);
        return "Sipariş " + orderId + " teslim edildi.";
    }

    @Override
    public String description() {
        return "Siparişi teslim et: " + orderId;
    }
}
