package com.restaurant.common;

/**
 * Mutfak işlemlerinde beklenen iş kuralı hatalarının sabit, İngilizce kodları.
 * CLI ve testler mesaj metni yerine bu kodlara göre karar verir.
 */
public enum KitchenErrorCode {
    /** Aynı orderId ile ikinci kez sipariş gönderildi. */
    DUPLICATE_ORDER,
    /** Mutfakta bulunmayan bir sipariş kimliği kullanıldı. */
    UNKNOWN_ORDER,
    /** Mutfakta bulunmayan bir görev kimliği kullanıldı. */
    UNKNOWN_TASK,
    /** Siparişin veya görevin mevcut durumunda izin verilmeyen bir geçiş denendi. */
    INVALID_TRANSITION,
    /** İstasyon kesintide, kapasitesi dolu veya görev sıradaki görev değil. */
    STATION_UNAVAILABLE,
    /** Kurtarma planı canlı mutfakla tutarsız (eksik, kopya veya başka istasyona taşınmış görev). */
    INVALID_PLAN,
    /** Plan, canlı mutfağın artık güncel olmayan bir revision'ı için hesaplanmış. */
    STALE_PLAN,
    /** Plan yönetici onayı (approved == true) taşımıyor. */
    PLAN_NOT_APPROVED,
    /** Aynı plan kimliği daha önce uygulanmış. */
    PLAN_ALREADY_APPLIED
}
