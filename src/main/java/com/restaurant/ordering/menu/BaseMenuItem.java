package com.restaurant.ordering.menu;

import com.restaurant.common.MenuItem;
import com.restaurant.common.StationType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * <b>ConcreteComponent</b> role of the Decorator pattern: a plain menu item without add-ons.
 * Price, preparation time and station are validated in the constructor; the object is immutable.
 */
public final class BaseMenuItem implements MenuItem {

    private final String name;
    private final String description;
    private final BigDecimal price;
    private final int prepTimeMinutes;
    private final StationType stationType;

    /**
     * @param name            item name (must not be blank)
     * @param description     detailed description (null is treated as empty)
     * @param price           non-negative price
     * @param prepTimeMinutes preparation time in minutes, greater than zero
     * @param stationType     target station (must not be null)
     * @throws IllegalArgumentException if any rule is violated
     */
    public BaseMenuItem(String name, String description, BigDecimal price,
                        int prepTimeMinutes, StationType stationType) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Item name must not be blank.");
        }
        Objects.requireNonNull(price, "Price must not be null.");
        if (price.signum() < 0) {
            throw new IllegalArgumentException("Price must not be negative.");
        }
        if (prepTimeMinutes <= 0) {
            throw new IllegalArgumentException("Preparation time must be greater than zero.");
        }
        this.name = name.strip();
        this.description = description == null ? "" : description.strip();
        this.price = price;
        this.prepTimeMinutes = prepTimeMinutes;
        this.stationType = Objects.requireNonNull(stationType, "StationType must not be null.");
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getDescription() {
        return description;
    }

    @Override
    public BigDecimal getPrice() {
        return price;
    }

    @Override
    public int getPrepTimeMinutes() {
        return prepTimeMinutes;
    }

    @Override
    public StationType getStationType() {
        return stationType;
    }

    @Override
    public List<String> getAddOns() {
        return List.of();
    }
}
