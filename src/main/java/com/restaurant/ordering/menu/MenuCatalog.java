package com.restaurant.ordering.menu;

import com.restaurant.common.MenuItem;
import com.restaurant.common.StationType;
import com.restaurant.ordering.decorator.ExtraCheeseDecorator;
import com.restaurant.ordering.decorator.ExtraIngredientDecorator;
import com.restaurant.ordering.decorator.PortionUpgradeDecorator;
import com.restaurant.ordering.decorator.SauceDecorator;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Sample menu and add-on catalog for demos and tests. Items are spread across the grill, fryer,
 * cold prep, beverage and oven stations; several items deliberately use the fryer so that
 * disruption scenarios behave realistically.
 */
public final class MenuCatalog {

    private final List<MenuItem> items = List.of(
            base("Grilled Meatballs", "Charcoal-grilled meatballs with rice", "185.00", 12, StationType.GRILL),
            base("Cheeseburger", "Beef patty, cheddar, pickles", "165.00", 10, StationType.GRILL),
            base("French Fries", "Crispy fries", "55.00", 6, StationType.FRYER),
            base("Chicken Nuggets", "8 crispy chicken nuggets", "95.00", 8, StationType.FRYER),
            base("Onion Rings", "Crispy onion rings", "60.00", 6, StationType.FRYER),
            base("Caesar Salad", "Lettuce, croutons, parmesan", "110.00", 5, StationType.COLD_PREP),
            base("Shepherd Salad", "Tomato, cucumber, pepper", "70.00", 4, StationType.COLD_PREP),
            base("Lemonade", "Freshly squeezed lemonade", "40.00", 2, StationType.BEVERAGE),
            base("Ayran", "Homemade ayran", "25.00", 1, StationType.BEVERAGE),
            base("Margherita Pizza", "Mozzarella, tomato sauce", "150.00", 14, StationType.OVEN)
    );

    private final List<AddOnOption> addOns = List.of(
            new AddOnOption("Extra Cheese (+15)", ExtraCheeseDecorator::new),
            new AddOnOption("Sauce: Hot (+5)", m -> new SauceDecorator(m, "Hot")),
            new AddOnOption("Sauce: Mayo (+5)", m -> new SauceDecorator(m, "Mayo")),
            new AddOnOption("Extra Mushroom (+10)", m -> new ExtraIngredientDecorator(m, "Mushroom")),
            new AddOnOption("Large Portion (+25)", PortionUpgradeDecorator::new)
    );

    /** Unmodifiable list of base items. */
    public List<MenuItem> getItems() {
        return items;
    }

    /** Unmodifiable list of selectable add-ons. */
    public List<AddOnOption> getAddOns() {
        return addOns;
    }

    /** Finds an item by name, ignoring case. */
    public Optional<MenuItem> findByName(String name) {
        String wanted = name == null ? "" : name.strip();
        return items.stream().filter(i -> i.getName().equalsIgnoreCase(wanted)).findFirst();
    }

    private static MenuItem base(String name, String desc, String price, int minutes, StationType station) {
        return new BaseMenuItem(name, desc, new BigDecimal(price), minutes, station);
    }
}
