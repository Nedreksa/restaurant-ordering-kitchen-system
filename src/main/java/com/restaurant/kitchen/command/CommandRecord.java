package com.restaurant.kitchen.command;

import com.restaurant.common.KitchenErrorCode;

import java.util.Objects;

/**
 * Çalıştırılan bir komutun değişmez geçmiş kaydı.
 *
 * @param sequence    1'den başlayan çalıştırma sırası
 * @param description komutun açıklaması
 * @param success     komut başarılı olduysa true
 * @param message     başarı mesajı veya hata açıklaması
 * @param errorCode   iş kuralı hatasının kodu; başarıda veya yapısal hatada null
 */
public record CommandRecord(int sequence, String description, boolean success, String message,
                            KitchenErrorCode errorCode) {
    public CommandRecord {
        if (sequence < 1) {
            throw new IllegalArgumentException("sequence 1'den başlamalıdır.");
        }
        Objects.requireNonNull(description, "description null olamaz.");
        message = (message == null) ? "" : message;
        if (success && errorCode != null) {
            throw new IllegalArgumentException("Başarılı kayıt hata kodu taşıyamaz.");
        }
    }
}
