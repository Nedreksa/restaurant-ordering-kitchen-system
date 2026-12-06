package com.restaurant.ordering.decorator;

import com.restaurant.common.MenuItem;

import java.math.BigDecimal;

/** Extra ingredient add-on (ConcreteDecorator): +10.00, +1 min. */
public final class ExtraIngredientDecorator extends PricedAddOnDecorator {

    /** Add-on fee. */
    public static final BigDecimal FEE = new BigDecimal("10.00");
    /** Minutes this add-on adds to preparation. */
    public static final int EXTRA_MINUTES = 1;

    /**
     * @param wrapped        the item to wrap
     * @param ingredientName the added ingredient (must not be blank)
     */
    public ExtraIngredientDecorator(MenuItem wrapped, String ingredientName) {
        super(wrapped, labelFor(ingredientName), FEE, EXTRA_MINUTES);
    }

    private static String labelFor(String ingredientName) {
        if (ingredientName == null || ingredientName.isBlank()) {
            throw new IllegalArgumentException("Ingredient name must not be blank.");
        }
        return "Extra " + ingredientName.strip();
    }
}
