package com.restaurant.ordering.decorator;

import com.restaurant.common.MenuItem;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Common <b>ConcreteDecorator</b> base for add-ons that contribute a fee, a label and extra
 * preparation time. Concrete add-ons (cheese, sauce, ingredient, portion) only supply their
 * constants; the accumulation logic lives here in one place.
 */
public abstract class PricedAddOnDecorator extends MenuItemDecorator {

    private final String label;
    private final BigDecimal fee;
    private final int extraMinutes;

    /**
     * @param wrapped      the item to wrap
     * @param label        add-on name (must not be blank)
     * @param fee          non-negative extra fee
     * @param extraMinutes non-negative extra preparation time
     */
    protected PricedAddOnDecorator(MenuItem wrapped, String label, BigDecimal fee, int extraMinutes) {
        super(wrapped);
        if (label == null || label.isBlank()) {
            throw new IllegalArgumentException("Add-on label must not be blank.");
        }
        Objects.requireNonNull(fee, "Add-on fee must not be null.");
        if (fee.signum() < 0) {
            throw new IllegalArgumentException("Add-on fee must not be negative.");
        }
        if (extraMinutes < 0) {
            throw new IllegalArgumentException("Extra time must not be negative.");
        }
        this.label = label.strip();
        this.fee = fee;
        this.extraMinutes = extraMinutes;
    }

    @Override
    public BigDecimal getPrice() {
        return getWrapped().getPrice().add(fee);
    }

    @Override
    public String getDescription() {
        String base = getWrapped().getDescription();
        return base.isEmpty() ? "+ " + label : base + " + " + label;
    }

    @Override
    public int getPrepTimeMinutes() {
        return getWrapped().getPrepTimeMinutes() + extraMinutes;
    }

    @Override
    public List<String> getAddOns() {
        List<String> all = new ArrayList<>(getWrapped().getAddOns());
        all.add(label);
        return List.copyOf(all);
    }
}
