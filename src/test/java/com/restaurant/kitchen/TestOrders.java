package com.restaurant.kitchen;

import com.restaurant.common.MenuItem;
import com.restaurant.common.Order;
import com.restaurant.common.OrderItem;
import com.restaurant.common.OrderPriority;
import com.restaurant.common.StationType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Mutfak testleri için Üye 1'in koduna bağlı olmayan sabit sipariş verisi.
 */
public final class TestOrders {

    private TestOrders() {
    }

    /** Tek kalem tanımı: kimlik, istasyon, adet ve birim süre. */
    public record Line(String itemId, StationType station, int quantity, int unitMinutes, List<String> addOns) {
        public Line(String itemId, StationType station, int unitMinutes) {
            this(itemId, station, 1, unitMinutes, List.of());
        }
    }

    public static Line line(String itemId, StationType station, int unitMinutes) {
        return new Line(itemId, station, unitMinutes);
    }

    public static Order order(String orderId, int table, Line... lines) {
        List<OrderItem> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Line line : lines) {
            MenuItem menuItem = menuItem("Ürün " + line.itemId(), line.station(), line.unitMinutes(), line.addOns());
            items.add(new OrderItem(line.itemId(), menuItem, line.quantity(), "",
                    line.unitMinutes() * line.quantity(), line.station()));
            total = total.add(menuItem.getPrice().multiply(BigDecimal.valueOf(line.quantity())));
        }
        return new Order(orderId, table, items, LocalDateTime.of(2026, 12, 2, 12, 0), "",
                OrderPriority.NORMAL, total);
    }

    public static MenuItem menuItem(String name, StationType station, int minutes, List<String> addOns) {
        List<String> frozenAddOns = List.copyOf(addOns);
        return new MenuItem() {
            @Override public String getName() { return name; }
            @Override public String getDescription() { return ""; }
            @Override public BigDecimal getPrice() { return new BigDecimal("100.00"); }
            @Override public int getPrepTimeMinutes() { return minutes; }
            @Override public StationType getStationType() { return station; }
            @Override public List<String> getAddOns() { return frozenAddOns; }
        };
    }
}
