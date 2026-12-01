package com.restaurant.simulation.scenario;

import com.restaurant.common.ItemStatus;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.common.StationSnapshot;
import com.restaurant.common.StationType;

import java.time.LocalDateTime;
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
                StationType.FRYER, new StationSnapshot(StationType.FRYER, true, 1, List.of(f2), List.of(f1)),
                StationType.GRILL, new StationSnapshot(StationType.GRILL, true, 1, List.of(g1, g2), List.of()),
                StationType.COLD_PREP, new StationSnapshot(StationType.COLD_PREP, true, 1, List.of(c3), List.of())));
    }

    private static KitchenTaskSnapshot task(String id, String orderId, int table, String name,
                                             StationType station, ItemStatus status, int remaining, int position) {
        return new KitchenTaskSnapshot(id, orderId, table, name, station, status, remaining, position);
    }
}
