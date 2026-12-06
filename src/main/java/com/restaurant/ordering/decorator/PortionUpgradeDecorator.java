package com.restaurant.ordering.decorator;

import com.restaurant.common.MenuItem;

import java.math.BigDecimal;

/** Large portion add-on (ConcreteDecorator): +25.00, +3 min. */
public final class PortionUpgradeDecorator extends PricedAddOnDecorator {

    /** Add-on fee. */
    public static final BigDecimal FEE = new BigDecimal("25.00");
    /** Minutes this add-on adds to preparation. */
    public static final int EXTRA_MINUTES = 3;

    /** @param wrapped the item to wrap */
    public PortionUpgradeDecorator(MenuItem wrapped) {
        super(wrapped, "Large Portion", FEE, EXTRA_MINUTES);
    }
}
