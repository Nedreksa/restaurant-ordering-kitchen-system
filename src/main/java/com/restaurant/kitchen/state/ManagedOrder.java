package com.restaurant.kitchen.state;

import com.restaurant.common.ItemStatus;
import com.restaurant.common.KitchenErrorCode;
import com.restaurant.common.KitchenOperationException;
import com.restaurant.common.Order;
import com.restaurant.common.OrderItem;
import com.restaurant.common.OrderStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.IntSupplier;

/**
 * State kalıbının bağlam (Context) sınıfı.
 *
 * <p>Üye 1'den gelen değişmez {@link Order} nesnesini sarar, aktif {@link OrderState}
 * referansını ve kalem durumlarını tutar. Tüm aksiyonları aktif duruma devreder ve her
 * başarılı geçişi mantıksal dakikasıyla geçmişe yazar. Yeni sipariş her zaman
 * {@link PlacedState} ile başlar.</p>
 *
 * <p>Durumu değiştiren yardımcı metotlar paket içidir; geçiş kurallarını yalnızca
 * {@code state} paketindeki durum sınıfları uygulayabilir.</p>
 */
public final class ManagedOrder {

    private final Order order;
    private final IntSupplier minuteClock;
    private final Map<String, ItemStatus> itemStatuses = new LinkedHashMap<>();
    private final List<OrderTransition> history = new ArrayList<>();
    private OrderState state = PlacedState.INSTANCE;

    /**
     * Mantıksal dakikası her zaman 0 olan bir bağlam oluşturur (testler ve basit kullanım için).
     */
    public ManagedOrder(Order order) {
        this(order, () -> 0);
    }

    /**
     * @param order       sarılacak doğrulanmış sipariş; null olamaz
     * @param minuteClock geçişlerin mantıksal dakikasını veren saat (ör. mutfağın simulatedMinute değeri)
     */
    public ManagedOrder(Order order, IntSupplier minuteClock) {
        this.order = Objects.requireNonNull(order, "order null olamaz.");
        this.minuteClock = Objects.requireNonNull(minuteClock, "minuteClock null olamaz.");
        for (OrderItem item : order.items()) {
            if (itemStatuses.putIfAbsent(item.itemId(), ItemStatus.QUEUED) != null) {
                throw new IllegalArgumentException("Siparişte itemId tekrarlanıyor: " + item.itemId());
            }
        }
    }

    // ---- Dışa açık aksiyonlar: hepsi aktif duruma devredilir ----

    /** @see OrderState#startPreparation(ManagedOrder) */
    public void startPreparation() {
        state.startPreparation(this);
    }

    /** @see OrderState#markReady(ManagedOrder) */
    public void markReady() {
        state.markReady(this);
    }

    /** @see OrderState#deliver(ManagedOrder) */
    public void deliver() {
        state.deliver(this);
    }

    /** @see OrderState#cancel(ManagedOrder) */
    public void cancel() {
        state.cancel(this);
    }

    /**
     * Kalemin istasyonda başladığını bildirir; ilk kalemde sipariş PREPARING olur.
     *
     * @throws KitchenOperationException {@link KitchenErrorCode#UNKNOWN_TASK} kalem bu siparişte yoksa
     * @throws InvalidOrderStateTransitionException geçiş izinli değilse
     */
    public void itemStarted(String itemId) {
        state.itemStarted(this, requireKnownItem(itemId));
    }

    /**
     * Kalemin hazır olduğunu bildirir; son kalemde sipariş READY olur.
     *
     * @throws KitchenOperationException {@link KitchenErrorCode#UNKNOWN_TASK} kalem bu siparişte yoksa
     * @throws InvalidOrderStateTransitionException geçiş izinli değilse
     */
    public void itemReady(String itemId) {
        state.itemReady(this, requireKnownItem(itemId));
    }

    // ---- Okuma ----

    public Order order() {
        return order;
    }

    public String orderId() {
        return order.orderId();
    }

    public OrderStatus status() {
        return state.status();
    }

    public String description() {
        return state.description();
    }

    public boolean isTerminal() {
        return state.isTerminal();
    }

    /** Kalemin güncel durumu. */
    public ItemStatus itemStatus(String itemId) {
        return itemStatuses.get(requireKnownItem(itemId));
    }

    /** Kalem durumlarının değiştirilemez kopyası (sipariş sırasıyla). */
    public Map<String, ItemStatus> itemStatuses() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(itemStatuses));
    }

    /** Başarılı geçişlerin değiştirilemez, zaman sıralı listesi. */
    public List<OrderTransition> history() {
        return List.copyOf(history);
    }

    // ---- Durum sınıflarının kullandığı paket içi yardımcılar ----

    void transitionTo(OrderState next, String reason) {
        Objects.requireNonNull(next, "next null olamaz.");
        history.add(new OrderTransition(state.status(), next.status(), minuteClock.getAsInt(),
                LocalDateTime.now(), reason));
        state = next;
    }

    void setItemStatus(String itemId, ItemStatus status) {
        itemStatuses.put(itemId, status);
    }

    void requireItemStatus(String itemId, OrderStatus orderStatus, ItemStatus... allowed) {
        ItemStatus current = itemStatuses.get(itemId);
        if (!Arrays.asList(allowed).contains(current)) {
            throw new InvalidOrderStateTransitionException(orderId(), orderStatus,
                    "kalem " + itemId + " geçişi", "Kalem " + current + " durumunda; beklenen: "
                    + Arrays.toString(allowed) + ".");
        }
    }

    boolean hasStartedItem() {
        return itemStatuses.values().stream()
                .anyMatch(s -> s == ItemStatus.IN_PROGRESS || s == ItemStatus.READY);
    }

    boolean allItemsReady() {
        return itemStatuses.values().stream().allMatch(s -> s == ItemStatus.READY);
    }

    private String requireKnownItem(String itemId) {
        String id = (itemId == null) ? "" : itemId.strip();
        if (!itemStatuses.containsKey(id)) {
            throw new KitchenOperationException(KitchenErrorCode.UNKNOWN_TASK,
                    "Sipariş " + orderId() + " içinde kalem bulunamadı: " + itemId);
        }
        return id;
    }
}
