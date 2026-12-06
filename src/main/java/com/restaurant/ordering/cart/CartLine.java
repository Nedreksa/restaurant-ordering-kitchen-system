package com.restaurant.ordering.cart;

import com.restaurant.common.MenuItem;

/**
 * A single line in the cart.
 *
 * @param menuItem item wrapped with its add-ons
 * @param quantity quantity (>= 1)
 * @param notes    item note
 */
public record CartLine(MenuItem menuItem, int quantity, String notes) { }
