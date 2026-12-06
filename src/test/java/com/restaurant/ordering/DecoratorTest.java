package com.restaurant.ordering;

import com.restaurant.common.MenuItem;
import com.restaurant.common.StationType;
import com.restaurant.ordering.decorator.ExtraCheeseDecorator;
import com.restaurant.ordering.decorator.ExtraIngredientDecorator;
import com.restaurant.ordering.decorator.PortionUpgradeDecorator;
import com.restaurant.ordering.decorator.SauceDecorator;
import com.restaurant.ordering.menu.BaseMenuItem;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DecoratorTest {

    private MenuItem burger() {
        return new BaseMenuItem("Burger", "Beef burger", new BigDecimal("100.00"), 10, StationType.GRILL);
    }

    @Test
    void singleAddOnAccumulatesPriceDescriptionAddOnsAndTime() {
        MenuItem item = new ExtraCheeseDecorator(burger());
        assertEquals(new BigDecimal("115.00"), item.getPrice());
        assertEquals("Beef burger + Extra Cheese", item.getDescription());
        assertEquals(List.of("Extra Cheese"), item.getAddOns());
        assertEquals(11, item.getPrepTimeMinutes());
    }

    @Test
    void multipleLayersAccumulateAndSameAddOnCanBeAddedTwice() {
        MenuItem item = new ExtraCheeseDecorator(new ExtraCheeseDecorator(
                new PortionUpgradeDecorator(new SauceDecorator(burger(), "Hot"))));
        assertEquals(new BigDecimal("160.00"), item.getPrice());
        assertEquals(15, item.getPrepTimeMinutes());
        assertEquals(List.of("Sauce: Hot", "Large Portion", "Extra Cheese", "Extra Cheese"),
                item.getAddOns());
        assertEquals("Beef burger + Sauce: Hot + Large Portion + Extra Cheese + Extra Cheese",
                item.getDescription());
    }

    @Test
    void stationTypeAndNameArePreserved() {
        MenuItem item = new ExtraIngredientDecorator(new ExtraCheeseDecorator(burger()), "Mushroom");
        assertEquals(StationType.GRILL, item.getStationType());
        assertEquals("Burger", item.getName());
    }

    @Test
    void baseItemIsNotMutatedByDecorating() {
        MenuItem base = burger();
        new ExtraCheeseDecorator(base);
        assertEquals(new BigDecimal("100.00"), base.getPrice());
        assertEquals(List.of(), base.getAddOns());
    }

    @Test
    void addOnListIsUnmodifiable() {
        MenuItem item = new ExtraCheeseDecorator(burger());
        assertThrows(UnsupportedOperationException.class, () -> item.getAddOns().add("x"));
    }

    @Test
    void invalidArgumentsAreRejected() {
        assertThrows(NullPointerException.class, () -> new ExtraCheeseDecorator(null));
        assertThrows(IllegalArgumentException.class, () -> new SauceDecorator(burger(), " "));
        assertThrows(IllegalArgumentException.class,
                () -> new BaseMenuItem("X", "", new BigDecimal("-1"), 5, StationType.FRYER));
        assertThrows(IllegalArgumentException.class,
                () -> new BaseMenuItem("X", "", BigDecimal.ONE, 0, StationType.FRYER));
        assertThrows(NullPointerException.class,
                () -> new BaseMenuItem("X", "", BigDecimal.ONE, 5, null));
    }
}
