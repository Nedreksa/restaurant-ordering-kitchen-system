package com.restaurant.simulation.scenario;

import com.restaurant.common.ItemStatus;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.common.StationSnapshot;
import com.restaurant.common.StationType;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Reproducible demo input; never registered as a production KitchenService. */
public final class DemoKitchenSnapshots {
    private DemoKitchenSnapshots() {
    }

    /** Two affected tables plus an unrelated cold-prep table; F1 is already active. */
    public static KitchenSnapshot disruptionExample() {
        KitchenTaskSnapshot f1 = task("F1", "ORD-1", 1, "Patates", StationType.FRYER, ItemStatus.IN_PROGRESS, 8, 0);
        KitchenTaskSnapshot f2 = task("F2", "ORD-2", 2, "Soğan halkası", StationType.FRYER, ItemStatus.QUEUED, 2, 0);
        KitchenTaskSnapshot g1 = task("G1", "ORD-1", 1, "Burger", StationType.GRILL, ItemStatus.QUEUED, 3, 0);
        KitchenTaskSnapshot g2 = task("G2", "ORD-2", 2, "Izgara", StationType.GRILL, ItemStatus.QUEUED, 7, 1);
        KitchenTaskSnapshot c3 = task("C3", "ORD-3", 3, "Salata", StationType.COLD_PREP, ItemStatus.QUEUED, 2, 0);
        return new KitchenSnapshot(LocalDateTime.of(2026, 11, 27, 12, 0), Map.of(
                StationType.FRYER, new StationSnapshot(StationType.FRYER, true, 1, List.of(f2), List.of(f1), 0, List.of()),
                StationType.GRILL, new StationSnapshot(StationType.GRILL, true, 1, List.of(g1, g2), List.of(), 0, List.of()),
                StationType.COLD_PREP, new StationSnapshot(StationType.COLD_PREP, true, 1, List.of(c3), List.of(), 0, List.of())), 0, 0);
    }

    /**
     * Five-station fixture for the scenario menu. Each station has unfinished
     * tasks, shared tables and unrelated tables so every preset has a visible effect.
     */
    public static KitchenSnapshot presentationExample() {
        KitchenSnapshot base = disruptionExample();
        var stations = new EnumMap<StationType, StationSnapshot>(StationType.class);
        stations.putAll(base.stations());
        var c3 = base.stations().get(StationType.COLD_PREP).queuedTasks().getFirst();
        var c4 = task("C4", "ORD-4", 4, "Soğuk garnitür", StationType.COLD_PREP, ItemStatus.QUEUED, 3, 1);
        var b1 = task("B1", "ORD-1", 1, "İçecek", StationType.BEVERAGE, ItemStatus.IN_PROGRESS, 2, 0);
        var b4 = task("B4", "ORD-4", 4, "Kahve", StationType.BEVERAGE, ItemStatus.QUEUED, 4, 0);
        var o4 = task("O4", "ORD-4", 4, "Fırın yemeği", StationType.OVEN, ItemStatus.IN_PROGRESS, 7, 0);
        var o5 = task("O5", "ORD-5", 5, "Pizza", StationType.OVEN, ItemStatus.QUEUED, 9, 0);
        stations.put(StationType.COLD_PREP,
                new StationSnapshot(StationType.COLD_PREP, true, 1, List.of(c3, c4), List.of(), 0, List.of()));
        stations.put(StationType.BEVERAGE,
                new StationSnapshot(StationType.BEVERAGE, true, 1, List.of(b4), List.of(b1), 0, List.of()));
        stations.put(StationType.OVEN,
                new StationSnapshot(StationType.OVEN, true, 1, List.of(o5), List.of(o4), 0, List.of()));
        return new KitchenSnapshot(base.capturedAt(), stations, base.revision(), base.simulatedMinute());
    }

    private static KitchenTaskSnapshot task(String id, String orderId, int table, String name,
                                             StationType station, ItemStatus status, int remaining, int position) {
        return new KitchenTaskSnapshot(id, orderId, table, name, station, status, remaining, position, null);
    }
}
