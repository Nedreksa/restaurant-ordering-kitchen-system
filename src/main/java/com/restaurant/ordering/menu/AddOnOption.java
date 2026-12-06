package com.restaurant.ordering.menu;

import com.restaurant.common.MenuItem;

import java.util.function.UnaryOperator;

/**
 * A selectable add-on in the menu: a display label and a factory function that wraps an item.
 *
 * @param label   name shown to the user
 * @param wrapper function that wraps an item with the matching decorator
 */
public record AddOnOption(String label, UnaryOperator<MenuItem> wrapper) {

    /** Wraps the given item with this add-on. */
    public MenuItem applyTo(MenuItem item) {
        return wrapper.apply(item);
    }
}
