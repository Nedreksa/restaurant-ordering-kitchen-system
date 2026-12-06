package com.restaurant.kitchen.station;

import com.restaurant.common.ItemStatus;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.common.OrderItem;
import com.restaurant.common.StationType;

import java.util.List;
import java.util.Objects;

/**
 * Canlı mutfakta tek bir sipariş kaleminin hazırlık görevi.
 *
 * <p>Bir {@link OrderItem} tam olarak bir görev üretir; görev kalemin tüm adedini temsil eder
 * ve süresi {@code totalPrepTimeMinutes} değeridir. Görev kimliği kalemin {@code itemId}
 * değeriyle aynıdır (deterministik eşleme).</p>
 *
 * <p>Durumu değiştiren metotlar paket içidir; görev yalnızca sahibi olan
 * {@link KitchenStation} tarafından değiştirilir. Dışarıya yalnızca değişmez
 * {@link KitchenTaskSnapshot} kopyası verilir.</p>
 */
public final class KitchenTask {

    private final String taskId;
    private final String orderId;
    private final int tableNumber;
    private final String itemName;
    private final StationType stationType;
    private final int totalMinutes;
    private ItemStatus status = ItemStatus.QUEUED;
    private int remainingMinutes;
    private Integer readyAtMinute;

    KitchenTask(String taskId, String orderId, int tableNumber, String itemName,
                StationType stationType, int totalMinutes) {
        this.taskId = requireText(taskId, "taskId");
        this.orderId = requireText(orderId, "orderId");
        if (tableNumber <= 0) {
            throw new IllegalArgumentException("tableNumber pozitif olmalıdır.");
        }
        this.tableNumber = tableNumber;
        this.itemName = requireText(itemName, "itemName");
        this.stationType = Objects.requireNonNull(stationType, "stationType null olamaz.");
        if (totalMinutes <= 0) {
            throw new IllegalArgumentException("Task duration must be positive.");
        }
        this.totalMinutes = totalMinutes;
        this.remainingMinutes = totalMinutes;
    }

    /**
     * Sipariş kaleminden görev üretir. Ürün adına adet ve eklenti özeti eklenir
     * (ör. "Burger x2 [Peynir, Sos]").
     */
    public static KitchenTask fromOrderItem(String orderId, int tableNumber, OrderItem item) {
        Objects.requireNonNull(item, "item null olamaz.");
        return new KitchenTask(item.itemId(), orderId, tableNumber, displayName(item),
                item.stationType(), item.totalPrepTimeMinutes());
    }

    private static String displayName(OrderItem item) {
        StringBuilder name = new StringBuilder(item.menuItem().getName().strip());
        if (item.quantity() > 1) {
            name.append(" x").append(item.quantity());
        }
        List<String> addOns = item.menuItem().getAddOns();
        if (addOns != null && !addOns.isEmpty()) {
            name.append(" [").append(String.join(", ", addOns)).append(']');
        }
        return name.toString();
    }

    // ---- Okuma ----

    public String taskId() {
        return taskId;
    }

    public String orderId() {
        return orderId;
    }

    public int tableNumber() {
        return tableNumber;
    }

    public String itemName() {
        return itemName;
    }

    public StationType stationType() {
        return stationType;
    }

    public int totalMinutes() {
        return totalMinutes;
    }

    public ItemStatus status() {
        return status;
    }

    public int remainingMinutes() {
        return remainingMinutes;
    }

    public Integer readyAtMinute() {
        return readyAtMinute;
    }

    /** Başlamamış (QUEUED veya DELAYED) görevlerde true. */
    public boolean isPending() {
        return status == ItemStatus.QUEUED || status == ItemStatus.DELAYED;
    }

    /** Verilen kuyruk/slot konumuyla değişmez bir anlık kopya üretir. */
    public KitchenTaskSnapshot toSnapshot(int position) {
        return new KitchenTaskSnapshot(taskId, orderId, tableNumber, itemName, stationType,
                status, remainingMinutes, position, readyAtMinute);
    }

    // ---- KitchenStation'ın kullandığı paket içi değişiklikler ----

    void markDelayed() {
        status = ItemStatus.DELAYED;
    }

    void markQueued() {
        status = ItemStatus.QUEUED;
    }

    void start() {
        status = ItemStatus.IN_PROGRESS;
    }

    void progress(int minutes) {
        remainingMinutes = Math.max(0, remainingMinutes - minutes);
    }

    void complete(int atMinute) {
        status = ItemStatus.READY;
        remainingMinutes = 0;
        readyAtMinute = atMinute;
    }

    void setRemainingMinutes(int minutes) {
        remainingMinutes = minutes;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " boş olamaz.");
        }
        return value.strip();
    }

    @Override
    public String toString() {
        return taskId + "(" + stationType + ", " + status + ", " + remainingMinutes + " min)";
    }
}
