package com.restaurant.kitchen.command;

import com.restaurant.common.KitchenService;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.Order;
import com.restaurant.common.OrderStatus;
import com.restaurant.common.RecoveryPlan;
import com.restaurant.kitchen.service.KitchenFacade;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Komut yönlendirmeli mutfak giriş noktası. Receiver {@link KitchenFacade}'dir.
 *
 * <ul>
 *   <li>{@link KitchenOperations} olarak mutfak konsolunun eylemlerini komutlara çevirir.</li>
 *   <li>{@link KitchenService} olarak diğer modüllere sunulabilir: okuma ve sipariş kabulü doğrudan
 *       facade'a gider; onaylı kurtarma planı {@link ApplyRecoveryPlanCommand} ile invoker
 *       üzerinden uygulanır ve komut geçmişine yazılır.</li>
 * </ul>
 */
public final class CommandKitchenOperations implements KitchenOperations, KitchenService {

    private final KitchenFacade kitchen;
    private final CommandInvoker invoker;

    public CommandKitchenOperations(KitchenFacade kitchen) {
        this(kitchen, new CommandInvoker());
    }

    public CommandKitchenOperations(KitchenFacade kitchen, CommandInvoker invoker) {
        this.kitchen = Objects.requireNonNull(kitchen, "kitchen null olamaz.");
        this.invoker = Objects.requireNonNull(invoker, "invoker null olamaz.");
    }

    // ---- KitchenOperations ----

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

    // ---- KitchenService ----

    @Override
    public void submitOrder(Order order) {
        kitchen.submitOrder(order);
    }

    @Override
    public Optional<OrderStatus> getOrderStatus(String orderId) {
        return kitchen.getOrderStatus(orderId);
    }

    @Override
    public KitchenSnapshot createSnapshot() {
        return kitchen.createSnapshot();
    }

    /**
     * Onaylı planı {@link ApplyRecoveryPlanCommand} ile uygular.
     *
     * @throws com.restaurant.common.KitchenOperationException plan reddedilirse (geçmişe yazıldıktan sonra)
     */
    @Override
    public void applyRecoveryPlan(RecoveryPlan plan) {
        invoker.execute(new ApplyRecoveryPlanCommand(kitchen, plan));
    }
}
