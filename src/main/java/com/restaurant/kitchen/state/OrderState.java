package com.restaurant.kitchen.state;

import com.restaurant.common.OrderStatus;

/**
 * State kalıbının durum arayüzü: bir siparişin yaşam döngüsü aksiyonlarını standartlaştırır.
 *
 * <p>Her somut durum yalnızca kendisinde izinli aksiyonları uygular; diğerleri
 * {@link InvalidOrderStateTransitionException} fırlatır. Hata durumunda bağlamın
 * durumu, kalem durumları ve geçmişi değişmez. Yeni bir durum eklemek mevcut
 * durumları değiştirmeden yeni bir sınıf yazmakla yapılır (açık/kapalı ilkesi).</p>
 */
public interface OrderState {

    /**
     * Siparişi PREPARING durumuna alır.
     *
     * @param order bağlam; önkoşul: en az bir kalem gerçekten başlamış olmalıdır
     * @throws InvalidOrderStateTransitionException mevcut durum izin vermiyorsa
     */
    void startPreparation(ManagedOrder order);

    /**
     * Siparişi READY durumuna alır.
     *
     * @param order bağlam; önkoşul: tüm kalemler READY olmalıdır
     * @throws InvalidOrderStateTransitionException mevcut durum izin vermiyorsa
     */
    void markReady(ManagedOrder order);

    /**
     * Siparişi DELIVERED (son) durumuna alır.
     *
     * @throws InvalidOrderStateTransitionException sipariş READY değilse
     */
    void deliver(ManagedOrder order);

    /**
     * Siparişi CANCELLED (son) durumuna alır.
     *
     * @throws InvalidOrderStateTransitionException sipariş hiçbir kalemi başlamamış PLACED değilse
     */
    void cancel(ManagedOrder order);

    /**
     * Bir kalemin istasyonda hazırlanmaya başladığını işler.
     * Yan etki: ilk kalem başladığında sipariş otomatik PREPARING olur.
     *
     * @throws InvalidOrderStateTransitionException durum veya kalem durumu izin vermiyorsa
     */
    void itemStarted(ManagedOrder order, String itemId);

    /**
     * Bir kalemin hazır olduğunu işler.
     * Yan etki: son kalem hazır olduğunda sipariş otomatik READY olur.
     *
     * @throws InvalidOrderStateTransitionException durum veya kalem durumu izin vermiyorsa
     */
    void itemReady(ManagedOrder order, String itemId);

    /** Bu durumun görüntüleme ve veri taşıma için kullanılan enum karşılığı. */
    OrderStatus status();

    /** Durumun kullanıcıya gösterilecek kısa açıklaması. */
    String description();

    /** Son durumlarda (DELIVERED, CANCELLED) true döner. */
    default boolean isTerminal() {
        return false;
    }
}
