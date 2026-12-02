package com.restaurant.kitchen.state;

import com.restaurant.common.KitchenErrorCode;
import com.restaurant.common.KitchenOperationException;
import com.restaurant.common.OrderStatus;

/**
 * İzin verilmeyen bir sipariş veya kalem geçişi denendiğinde fırlatılır.
 * Hata kodu her zaman {@link KitchenErrorCode#INVALID_TRANSITION} olur; sipariş durumu değişmez.
 */
public class InvalidOrderStateTransitionException extends KitchenOperationException {

    private final String orderId;
    private final OrderStatus currentStatus;

    public InvalidOrderStateTransitionException(String orderId, OrderStatus currentStatus,
                                                String action, String reason) {
        super(KitchenErrorCode.INVALID_TRANSITION,
                "Sipariş " + orderId + " " + currentStatus + " durumunda; " + action
                        + " yapılamaz. " + reason);
        this.orderId = orderId;
        this.currentStatus = currentStatus;
    }

    public String getOrderId() {
        return orderId;
    }

    public OrderStatus getCurrentStatus() {
        return currentStatus;
    }
}
