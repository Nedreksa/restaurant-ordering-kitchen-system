package com.restaurant.common;

import java.math.BigDecimal;
import java.util.List;

/**
 * Hem Decorator kalıbının temel bileşeni hem de tüm modüllerin güvenle okuyabileceği
 * salt-okunur menü ürünü sözleşmesi.
 */
public interface MenuItem {

    String getName();

    String getDescription();

    BigDecimal getPrice();

    int getPrepTimeMinutes();

    StationType getStationType();

    /**
     * Ürüne uygulanan eklentilerin değiştirilemez listesini döndürür.
     */
    List<String> getAddOns();
}
