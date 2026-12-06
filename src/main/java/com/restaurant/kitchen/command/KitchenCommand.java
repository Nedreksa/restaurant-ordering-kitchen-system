package com.restaurant.kitchen.command;

/**
 * Command kalıbının komut arayüzü: tek bir mutfak eylemini nesne olarak temsil eder.
 *
 * <p>Komut, doğrulanmış eylemi receiver olan {@code KitchenFacade}'e iletir; iş kurallarını
 * kendisi uygulamaz. {@link CommandInvoker} tüm komutları aynı yoldan çalıştırır ve
 * sonucunu geçmişe yazar. Undo/redo kapsam dışıdır.</p>
 */
public interface KitchenCommand {

    /**
     * Eylemi receiver üzerinde çalıştırır.
     *
     * @return kullanıcıya gösterilecek kısa başarı mesajı
     * @throws com.restaurant.common.KitchenOperationException iş kuralı ihlalinde; canlı durum değişmez
     */
    String execute();

    /** Geçmişte ve ekranda gösterilecek kısa eylem açıklaması (ör. "Görevi başlat: F1"). */
    String description();
}
