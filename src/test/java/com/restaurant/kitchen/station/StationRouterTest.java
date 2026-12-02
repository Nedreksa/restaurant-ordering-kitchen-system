package com.restaurant.kitchen.station;

import com.restaurant.common.ItemStatus;
import com.restaurant.common.KitchenErrorCode;
import com.restaurant.common.KitchenOperationException;
import com.restaurant.common.Order;
import com.restaurant.common.StationType;
import com.restaurant.kitchen.TestOrders;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.restaurant.kitchen.TestOrders.line;
import static org.junit.jupiter.api.Assertions.*;

class StationRouterTest {

    @Test
    void splitsMultiStationOrderIntoCorrectQueues() {
        StationRouter router = StationRouter.withAllStations();
        Order order = TestOrders.order("ORD-1", 4,
                line("F1", StationType.FRYER, 8),
                line("G1", StationType.GRILL, 3),
                line("C1", StationType.COLD_PREP, 2));

        List<KitchenTask> tasks = router.route(order);

        assertEquals(List.of("F1", "G1", "C1"), tasks.stream().map(KitchenTask::taskId).toList());
        assertQueue(router, StationType.FRYER, "F1");
        assertQueue(router, StationType.GRILL, "G1");
        assertQueue(router, StationType.COLD_PREP, "C1");
        assertQueue(router, StationType.BEVERAGE);
        KitchenTask fryerTask = router.findTask("F1").orElseThrow();
        assertEquals("ORD-1", fryerTask.orderId());
        assertEquals(4, fryerTask.tableNumber());
        assertEquals(ItemStatus.QUEUED, fryerTask.status());
    }

    @Test
    void oneTaskCoversWholeQuantityAndShowsAddOns() {
        StationRouter router = StationRouter.withAllStations();
        Order order = TestOrders.order("ORD-1", 1,
                new TestOrders.Line("G1", StationType.GRILL, 2, 6, List.of("Peynir", "Sos")));

        KitchenTask task = router.route(order).getFirst();

        assertEquals(12, task.totalMinutes(), "Adet 2 x birim süre 6 = 12 dk tek görev.");
        assertEquals("Ürün G1 x2 [Peynir, Sos]", task.itemName());
        assertEquals(1, router.station(StationType.GRILL).orElseThrow().taskCount());
    }

    @Test
    void ordersQueueInArrivalOrder() {
        StationRouter router = StationRouter.withAllStations();

        router.route(TestOrders.order("ORD-1", 1, line("F1", StationType.FRYER, 8)));
        router.route(TestOrders.order("ORD-2", 2, line("F2", StationType.FRYER, 2)));
        router.route(TestOrders.order("ORD-3", 3, line("F3", StationType.FRYER, 3)));

        assertQueue(router, StationType.FRYER, "F1", "F2", "F3");
    }

    @Test
    void missingStationRejectsWholeOrderWithoutPartialRouting() {
        StationRouter router = new StationRouter(Map.of(StationType.FRYER, 1, StationType.GRILL, 1));
        Order order = TestOrders.order("ORD-1", 1,
                line("F1", StationType.FRYER, 8),
                line("O1", StationType.OVEN, 10));

        var exception = assertThrows(KitchenOperationException.class, () -> router.route(order));

        assertEquals(KitchenErrorCode.STATION_UNAVAILABLE, exception.getErrorCode());
        assertQueue(router, StationType.FRYER);
    }

    @Test
    void duplicateTaskIdRejectsWithoutPartialRouting() {
        StationRouter router = StationRouter.withAllStations();
        router.route(TestOrders.order("ORD-1", 1, line("F1", StationType.FRYER, 8)));

        assertThrows(IllegalArgumentException.class, () -> router.route(TestOrders.order("ORD-2", 2,
                line("G9", StationType.GRILL, 3),
                line("F1", StationType.FRYER, 2))));

        assertQueue(router, StationType.GRILL);
        assertQueue(router, StationType.FRYER, "F1");
    }

    @Test
    void removeOrderClearsItsTasksFromEveryStation() {
        StationRouter router = StationRouter.withAllStations();
        router.route(TestOrders.order("ORD-1", 1,
                line("F1", StationType.FRYER, 8), line("G1", StationType.GRILL, 3)));
        router.route(TestOrders.order("ORD-2", 2, line("F2", StationType.FRYER, 2)));

        assertEquals(2, router.removeOrder("ORD-1"));
        assertQueue(router, StationType.FRYER, "F2");
        assertQueue(router, StationType.GRILL);
    }

    @Test
    void stationMapCannotBeModified() {
        StationRouter router = StationRouter.withAllStations();

        assertThrows(UnsupportedOperationException.class, () -> router.stations().clear());
        assertEquals(StationType.values().length, router.stations().size());
    }

    private static void assertQueue(StationRouter router, StationType type, String... expectedIds) {
        assertEquals(List.of(expectedIds), router.station(type).orElseThrow().queuedTasks().stream()
                .map(KitchenTask::taskId).toList());
    }
}
