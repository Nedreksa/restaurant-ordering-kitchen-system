package com.restaurant.ordering.builder;

import com.restaurant.common.MenuItem;
import com.restaurant.common.Order;
import com.restaurant.common.OrderPriority;
import com.restaurant.ordering.decorator.ExtraCheeseDecorator;
import com.restaurant.ordering.decorator.PortionUpgradeDecorator;
import com.restaurant.ordering.decorator.SauceDecorator;
import com.restaurant.ordering.menu.MenuCatalog;

import java.util.List;

/**
 * Optional <b>Director</b> role of the Builder pattern: produces repeatable, multi-station
 * ready-made orders for demos (fryer, grill, cold prep, beverage, oven).
 */
public final class OrderDirector {

    private final MenuCatalog catalog;

    /** @param catalog the catalog items are taken from */
    public OrderDirector(MenuCatalog catalog) {
        this.catalog = catalog;
    }

    /** Fryer-heavy order. */
    public Order fryerOrder(int table) {
        return new OrderBuilder().tableNumber(table)
                .addItem(new PortionUpgradeDecorator(item("French Fries")), 2, "Light salt")
                .addItem(new SauceDecorator(item("Chicken Nuggets"), "Hot"), 1)
                .addItem(item("Onion Rings"), 1)
                .addItem(item("Ayran"), 3)
                .build();
    }

    /** Grill + cold prep + beverage order. */
    public Order grillOrder(int table) {
        return new OrderBuilder().tableNumber(table)
                .addItem(new ExtraCheeseDecorator(item("Cheeseburger")), 2, "Medium")
                .addItem(item("Grilled Meatballs"), 1)
                .addItem(item("Caesar Salad"), 1)
                .addItem(item("Lemonade"), 2)
                .priority(OrderPriority.HIGH)
                .orderNotes("Drinks first")
                .build();
    }

    /** Mixed oven + cold prep + fryer order. */
    public Order mixedOrder(int table) {
        return new OrderBuilder().tableNumber(table)
                .addItem(new ExtraCheeseDecorator(item("Margherita Pizza")), 1)
                .addItem(item("Shepherd Salad"), 2)
                .addItem(item("French Fries"), 1)
                .addItem(item("Lemonade"), 1)
                .build();
    }

    /** Standard demo order set (tables 1, 2 and 3). */
    public List<Order> demoOrders() {
        return List.of(fryerOrder(1), grillOrder(2), mixedOrder(3));
    }

    private MenuItem item(String name) {
        return catalog.findByName(name)
                .orElseThrow(() -> new InvalidOrderException("Item not in catalog: " + name));
    }
}
