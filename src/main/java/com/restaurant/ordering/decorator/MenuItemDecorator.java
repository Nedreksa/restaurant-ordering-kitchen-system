package com.restaurant.ordering.decorator;

import com.restaurant.common.MenuItem;
import com.restaurant.common.StationType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Abstract <b>Decorator</b> role of the Decorator pattern. By default it delegates every call to the
 * wrapped {@link MenuItem}; concrete add-ons override only the methods they affect.
 * This allows unlimited add-on combinations to be layered at runtime without a subclass per
 * combination. Because {@link #getStationType()} is delegated, add-ons never change the station.
 */
public abstract class MenuItemDecorator implements MenuItem {

    private final MenuItem wrapped;

    /**
     * @param wrapped the item to wrap; must not be null
     */
    protected MenuItemDecorator(MenuItem wrapped) {
        this.wrapped = Objects.requireNonNull(wrapped, "Wrapped item must not be null.");
    }

    /** Returns the wrapped item. */
    protected MenuItem getWrapped() {
        return wrapped;
    }

    @Override
    public String getName() {
        return wrapped.getName();
    }

    @Override
    public String getDescription() {
        return wrapped.getDescription();
    }

    @Override
    public BigDecimal getPrice() {
        return wrapped.getPrice();
    }

    @Override
    public int getPrepTimeMinutes() {
        return wrapped.getPrepTimeMinutes();
    }

    @Override
    public StationType getStationType() {
        return wrapped.getStationType();
    }

    @Override
    public List<String> getAddOns() {
        return wrapped.getAddOns();
    }
}
