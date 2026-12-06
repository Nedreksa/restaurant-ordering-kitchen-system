package com.restaurant.kitchen.cli;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.common.MenuItem;
import com.restaurant.common.Order;
import com.restaurant.common.OrderItem;
import com.restaurant.common.OrderPriority;
import com.restaurant.common.PlannedTaskEntry;
import com.restaurant.common.RecoveryPlan;
import com.restaurant.common.StationSnapshot;
import com.restaurant.common.StationType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Geliştirme amaçlı veri yükleyici: Üye 1 ve Üye 3'ün kodu olmadan mutfak modülünü
 * çalıştırmak için örnek siparişler ve sahte (onaylı) bir kurtarma planı üretir.
 *
 * <p>Siparişler PROJECT_GUIDE bölüm 7'deki demo verisidir: üç masa, FRYER F1/F2/F3
 * (8/2/3 dk) ve GRILL G1/G2/G3 (3/7/2 dk). Gerçek planlar simülasyon modülünden gelir;
 * buradaki plan yalnızca uygulama akışını göstermek içindir.</p>
 */
public final class KitchenDemoData {

    private static final LocalDateTime DEMO_TIME = LocalDateTime.of(2026, 12, 9, 12, 0);

    private KitchenDemoData() {
    }

    /** Rehberdeki üç masalık demo siparişleri. */
    public static List<Order> guideOrders() {
        return List.of(
                order("ORD-1", 1,
                        item("F1", "French Fries", StationType.FRYER, 8, List.of()),
                        item("G1", "Meatballs", StationType.GRILL, 3, List.of("Hot Sauce"))),
                order("ORD-2", 2,
                        item("F2", "Onion Rings", StationType.FRYER, 2, List.of()),
                        item("G2", "Grilled Chicken", StationType.GRILL, 7, List.of("Cheese"))),
                order("ORD-3", 3,
                        item("F3", "Nugget", StationType.FRYER, 3, List.of()),
                        item("G3", "Sausage", StationType.GRILL, 2, List.of())));
    }

    /**
     * Verilen görüntü için sahte, onaylı bir plan üretir: FRYER (yoksa ilk istasyon) 5 dk kapalı
     * senaryosu ile her istasyonda ilk iki bekleyen görevin yeri değiştirilir. Demo verisinde
     * sonuç TableSync sırasıyla aynıdır (FRYER F2,F1,F3 / GRILL G2,G1,G3).
     */
    public static RecoveryPlan sampleApprovedPlan(KitchenSnapshot snapshot) {
        StationType target = snapshot.stations().containsKey(StationType.FRYER)
                ? StationType.FRYER : snapshot.stations().keySet().stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("The kitchen has no stations."));
        DisruptionScenario scenario = new DisruptionScenario("DEMO-OUTAGE", target + " out for 5 min (demo)",
                target, 5, 1.0, "Fake scenario for development");

        List<PlannedTaskEntry> entries = new ArrayList<>();
        Map<String, Integer> waitByOrder = new HashMap<>();
        Map<Integer, Integer> waitByTable = new HashMap<>();
        for (StationSnapshot station : snapshot.stations().values()) {
            List<KitchenTaskSnapshot> queue = new ArrayList<>(station.queuedTasks());
            if (queue.size() >= 2) {
                queue.add(0, queue.remove(1));
            }
            int clock = station.stationType() == target ? scenario.outageMinutes() : 0;
            for (int position = 0; position < queue.size(); position++) {
                KitchenTaskSnapshot task = queue.get(position);
                int end = clock + task.remainingMinutes();
                entries.add(new PlannedTaskEntry(task.taskId(), task.orderId(), task.tableNumber(),
                        station.stationType(), position, clock, end));
                waitByOrder.merge(task.orderId(), end, Math::max);
                waitByTable.merge(task.tableNumber(), end, Math::max);
                clock = end;
            }
        }
        double average = waitByOrder.values().stream().mapToLong(Integer::longValue).average().orElse(0.0);
        return new RecoveryPlan("DEMO-PLAN-" + snapshot.revision(), snapshot.revision(), scenario,
                "Demo (fake plan)", "The first two waiting tasks swap places at every station.",
                List.copyOf(waitByOrder.keySet()), entries, waitByOrder, waitByTable, average, 0, false)
                .approve();
    }

    private static Order order(String orderId, int table, OrderItem... items) {
        BigDecimal total = BigDecimal.ZERO;
        for (OrderItem item : items) {
            total = total.add(item.menuItem().getPrice().multiply(BigDecimal.valueOf(item.quantity())));
        }
        return new Order(orderId, table, List.of(items), DEMO_TIME, "", OrderPriority.NORMAL, total);
    }

    private static OrderItem item(String itemId, String name, StationType station, int minutes, List<String> addOns) {
        DemoMenuItem menuItem = new DemoMenuItem(name, new BigDecimal("150.00"), minutes, station, List.copyOf(addOns));
        return new OrderItem(itemId, menuItem, 1, "", minutes, station);
    }

    /** Yalnızca demo verisi için değişmez menü ürünü. */
    private record DemoMenuItem(String name, BigDecimal price, int minutes, StationType station,
                                List<String> addOns) implements MenuItem {
        @Override public String getName() { return name; }
        @Override public String getDescription() { return "Demo item"; }
        @Override public BigDecimal getPrice() { return price; }
        @Override public int getPrepTimeMinutes() { return minutes; }
        @Override public StationType getStationType() { return station; }
        @Override public List<String> getAddOns() { return addOns; }
    }
}
