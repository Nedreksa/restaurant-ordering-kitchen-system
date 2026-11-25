package com.restaurant.common;

import java.util.Optional;

/**
 * Sipariş, Mutfak ve Simülasyon modüllerini birbirine bağlayan ana servis sözleşmesi.
 */
public interface KitchenService {

    /**
     * Doğrulanmış yeni bir siparişi kabul eder ve kalemlerini ilgili istasyon kuyruklarına dağıtır.
     */
    void submitOrder(Order order);

    /**
     * Belirtilen siparişin güncel yaşam döngüsü durumunu döndürür.
     */
    Optional<OrderStatus> getOrderStatus(String orderId);

    /**
     * Canlı mutfak kuyruğundan izole, derin kopyalı ve salt-okunur bir anlık görüntü üretir.
     */
    KitchenSnapshot createSnapshot();

    /**
     * Yalnızca yönetici onayından (approved == true) geçen bir kurtarma planını canlı kuyruğa uygular.
     * Onaysız veya tutarsız planlar reddedilir.
     */
    void applyRecoveryPlan(RecoveryPlan plan);
}
