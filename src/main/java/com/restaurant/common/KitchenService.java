package com.restaurant.common;

import java.util.Optional;

/**
 * Sipariş, Mutfak ve Simülasyon modüllerini birbirine bağlayan ana servis sözleşmesi.
 *
 * <p>İş kuralı ihlalleri {@link KitchenOperationException} ile bildirilir; bu durumda
 * canlı mutfak durumu ve revision değişmez.</p>
 */
public interface KitchenService {

    /**
     * Doğrulanmış yeni bir siparişi kabul eder ve kalemlerini ilgili istasyon kuyruklarına dağıtır.
     *
     * @throws KitchenOperationException {@link KitchenErrorCode#DUPLICATE_ORDER} aynı orderId daha önce gönderildiyse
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
     *
     * @throws KitchenOperationException {@link KitchenErrorCode#PLAN_NOT_APPROVED},
     *         {@link KitchenErrorCode#STALE_PLAN}, {@link KitchenErrorCode#INVALID_PLAN} veya
     *         {@link KitchenErrorCode#PLAN_ALREADY_APPLIED}; hata durumunda kuyruk değişmez
     */
    void applyRecoveryPlan(RecoveryPlan plan);
}
