package com.restaurant.common;

import java.util.Objects;

/**
 * Mutfak işleminin bir iş kuralı nedeniyle reddedildiğini bildiren ortak hata.
 *
 * <p>Bu hata fırlatıldığında canlı mutfak durumu, revision ve işlem geçmişi değişmeden kalır.
 * CLI mesajı kullanıcıya gösterir ve çalışmaya devam eder. Yapısal (constructor) doğrulama
 * hataları için {@link IllegalArgumentException} kullanılmaya devam edilir.</p>
 */
public class KitchenOperationException extends RuntimeException {

    private final KitchenErrorCode errorCode;

    /**
     * @param errorCode hatanın sabit kodu; null olamaz
     * @param message   kullanıcıya gösterilecek açıklama; boş olamaz
     * @throws NullPointerException     errorCode null ise
     * @throws IllegalArgumentException message boş ise
     */
    public KitchenOperationException(KitchenErrorCode errorCode, String message) {
        super(requireMessage(message));
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode null olamaz.");
    }

    /**
     * @param errorCode hatanın sabit kodu; null olamaz
     * @param message   kullanıcıya gösterilecek açıklama; boş olamaz
     * @param cause     hatanın altta yatan nedeni
     */
    public KitchenOperationException(KitchenErrorCode errorCode, String message, Throwable cause) {
        super(requireMessage(message), cause);
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode null olamaz.");
    }

    /** Hatanın sabit kodunu döndürür. */
    public KitchenErrorCode getErrorCode() {
        return errorCode;
    }

    private static String requireMessage(String message) {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Hata mesajı boş olamaz.");
        }
        return message.strip();
    }
}
