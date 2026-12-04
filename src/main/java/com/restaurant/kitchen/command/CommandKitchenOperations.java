package com.restaurant.kitchen.command;

import com.restaurant.kitchen.service.KitchenFacade;

import java.util.List;
import java.util.Objects;

/**
 * {@link KitchenOperations} uygulaması: her çağrı için ilgili komutu oluşturur ve
 * {@link CommandInvoker} ile çalıştırır. Receiver {@link KitchenFacade}'dir.
 */
public final class CommandKitchenOperations implements KitchenOperations {

    private final KitchenFacade kitchen;
    private final CommandInvoker invoker;

    public CommandKitchenOperations(KitchenFacade kitchen) {
        this(kitchen, new CommandInvoker());
    }

    public CommandKitchenOperations(KitchenFacade kitchen, CommandInvoker invoker) {
        this.kitchen = Objects.requireNonNull(kitchen, "kitchen null olamaz.");
        this.invoker = Objects.requireNonNull(invoker, "invoker null olamaz.");
    }

    @Override
    public String startTask(String taskId) {
        return invoker.execute(new StartPreparationCommand(kitchen, taskId));
    }

    @Override
    public String completeTask(String taskId) {
        return invoker.execute(new MarkReadyCommand(kitchen, taskId));
    }

    @Override
    public String deliverOrder(String orderId) {
        return invoker.execute(new DeliverOrderCommand(kitchen, orderId));
    }

    @Override
    public String cancelOrder(String orderId) {
        return invoker.execute(new CancelOrderCommand(kitchen, orderId));
    }

    @Override
    public String advanceMinutes(int minutes) {
        return invoker.execute(new AdvanceTimeCommand(kitchen, minutes));
    }

    @Override
    public List<CommandRecord> commandHistory() {
        return invoker.history();
    }
}
