package com.restaurant.ordering.decorator;

import com.restaurant.common.MenuItem;

import java.math.BigDecimal;

/** Sauce choice add-on (ConcreteDecorator): +5.00, no effect on preparation time. */
public final class SauceDecorator extends PricedAddOnDecorator {

    /** Add-on fee. */
    public static final BigDecimal FEE = new BigDecimal("5.00");

    /**
     * @param wrapped   the item to wrap
     * @param sauceName name of the chosen sauce (must not be blank)
     */
    public SauceDecorator(MenuItem wrapped, String sauceName) {
        super(wrapped, labelFor(sauceName), FEE, 0);
    }

    private static String labelFor(String sauceName) {
        if (sauceName == null || sauceName.isBlank()) {
            throw new IllegalArgumentException("Sauce name must not be blank.");
        }
        return "Sauce: " + sauceName.strip();
    }
}
