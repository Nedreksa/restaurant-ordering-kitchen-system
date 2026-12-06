package com.restaurant.ordering.decorator;

import com.restaurant.common.MenuItem;

import java.math.BigDecimal;

/** Extra cheese add-on (ConcreteDecorator): +15.00, +1 min. */
public final class ExtraCheeseDecorator extends PricedAddOnDecorator {

    /** Add-on fee. */
    public static final BigDecimal FEE = new BigDecimal("15.00");
    /** Minutes this add-on adds to preparation. */
    public static final int EXTRA_MINUTES = 1;

    /** @param wrapped the item to wrap */
    public ExtraCheeseDecorator(MenuItem wrapped) {
        super(wrapped, "Extra Cheese", FEE, EXTRA_MINUTES);
    }
}
