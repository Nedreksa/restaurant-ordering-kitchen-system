package com.restaurant.kitchen.station;

import com.restaurant.common.ItemStatus;
import com.restaurant.common.KitchenErrorCode;
import com.restaurant.common.KitchenOperationException;
import com.restaurant.common.StationSnapshot;
import com.restaurant.common.StationType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KitchenStationTest {

    @Test
    void startsOnlyTheNextTaskWhenCapacityAllows() {
        KitchenStation fryer = station(1, "F1", "F2");

        assertError(KitchenErrorCode.STATION_UNAVAILABLE, () -> fryer.startTask("F2"));
        fryer.startTask("F1");
        assertError(KitchenErrorCode.STATION_UNAVAILABLE, () -> fryer.startTask("F2"));

        assertEquals(List.of("F1"), ids(fryer.activeTasks()));
        assertEquals(List.of("F2"), ids(fryer.queuedTasks()));
        assertEquals(ItemStatus.IN_PROGRESS, fryer.findTask("F1").orElseThrow().status());
    }

    @Test
    void capacityTwoRunsTwoTasksInParallel() {
        KitchenStation fryer = station(2, "F1", "F2", "F3");

        fryer.startTask("F1");
        fryer.startTask("F2");

        assertEquals(List.of("F1", "F2"), ids(fryer.activeTasks()));
        assertError(KitchenErrorCode.STATION_UNAVAILABLE, () -> fryer.startTask("F3"));
    }

    @Test
    void completesOnlyFinishedActiveTasks() {
        KitchenStation fryer = station(1, "F1");

        assertError(KitchenErrorCode.INVALID_TRANSITION, () -> fryer.completeTask("F1", 0));
        fryer.startTask("F1");
        assertError(KitchenErrorCode.INVALID_TRANSITION, () -> fryer.completeTask("F1", 0));

        fryer.advance(5);
        KitchenTask done = fryer.completeTask("F1", 5);

        assertEquals(ItemStatus.READY, done.status());
        assertEquals(5, done.readyAtMinute());
        assertEquals(List.of("F1"), ids(fryer.readyTasks()));
        assertTrue(fryer.activeTasks().isEmpty());
        assertError(KitchenErrorCode.INVALID_TRANSITION, () -> fryer.startTask("F1"));
    }

    @Test
    void advanceOnlyProgressesActiveTasks() {
        KitchenStation fryer = station(1, "F1", "F2");
        fryer.startTask("F1");

        fryer.advance(3);

        assertEquals(2, fryer.findTask("F1").orElseThrow().remainingMinutes());
        assertEquals(5, fryer.findTask("F2").orElseThrow().remainingMinutes());
        assertEquals(List.of("F2"), ids(fryer.queuedTasks()), "Bekleyen görev otomatik başlamaz.");
    }

    @Test
    void outageDelaysPendingTasksAndPausesActiveOnes() {
        KitchenStation fryer = station(1, "F1", "F2");
        fryer.startTask("F1");

        fryer.startOutage(4);

        assertFalse(fryer.isOperational());
        assertEquals(ItemStatus.DELAYED, fryer.findTask("F2").orElseThrow().status());
        assertEquals(ItemStatus.IN_PROGRESS, fryer.findTask("F1").orElseThrow().status());

        fryer.advance(6);

        assertTrue(fryer.isOperational());
        assertEquals(3, fryer.findTask("F1").orElseThrow().remainingMinutes(),
                "Yalnızca kesinti sonrası 2 dakika aktif görevden düşer.");
        assertEquals(ItemStatus.QUEUED, fryer.findTask("F2").orElseThrow().status());
    }

    @Test
    void cannotStartDuringOutageAndOutagesDoNotAdd() {
        KitchenStation fryer = station(1, "F1");
        fryer.startOutage(5);
        fryer.startOutage(3);

        assertEquals(5, fryer.outageRemainingMinutes());
        assertError(KitchenErrorCode.STATION_UNAVAILABLE, () -> fryer.startTask("F1"));
    }

    @Test
    void taskAddedDuringOutageIsDelayed() {
        KitchenStation fryer = new KitchenStation(StationType.FRYER, 1);
        fryer.startOutage(2);

        fryer.enqueue(task("F1"));

        assertEquals(ItemStatus.DELAYED, fryer.findTask("F1").orElseThrow().status());
    }

    @Test
    void rejectsWrongStationAndDuplicateTasks() {
        KitchenStation fryer = station(1, "F1");

        assertThrows(IllegalArgumentException.class, () -> fryer.enqueue(
                new KitchenTask("G1", "ORD-1", 1, "Köfte", StationType.GRILL, 5)));
        assertThrows(IllegalArgumentException.class, () -> fryer.enqueue(task("F1")));
        assertError(KitchenErrorCode.UNKNOWN_TASK, () -> fryer.startTask("X9"));
    }

    @Test
    void removeOrderClearsAllListsOfThatOrder() {
        KitchenStation fryer = new KitchenStation(StationType.FRYER, 2);
        fryer.enqueue(new KitchenTask("F1", "ORD-1", 1, "Patates", StationType.FRYER, 5));
        fryer.enqueue(new KitchenTask("F2", "ORD-2", 2, "Patates", StationType.FRYER, 5));
        fryer.enqueue(new KitchenTask("F3", "ORD-1", 1, "Soğan", StationType.FRYER, 5));
        fryer.startTask("F1");

        assertEquals(2, fryer.removeOrder("ORD-1"));
        assertEquals(List.of("F2"), ids(fryer.queuedTasks()));
        assertTrue(fryer.activeTasks().isEmpty());
    }

    @Test
    void snapshotIsADetachedCopyWithContiguousPositions() {
        KitchenStation fryer = station(1, "F1", "F2", "F3");
        fryer.startTask("F1");

        StationSnapshot snapshot = fryer.toSnapshot();
        fryer.advance(2);
        fryer.startOutage(3);

        assertTrue(snapshot.operational());
        assertEquals(List.of(0, 1), snapshot.queuedTasks().stream().map(t -> t.queuePosition()).toList());
        assertEquals(5, snapshot.activeTasks().getFirst().remainingMinutes(), "Snapshot sonradan değişmemeli.");
        assertEquals(ItemStatus.QUEUED, snapshot.queuedTasks().getFirst().status());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.queuedTasks().clear());
    }

    @Test
    void exposedListsAreCopies() {
        KitchenStation fryer = station(1, "F1");

        assertThrows(UnsupportedOperationException.class, () -> fryer.queuedTasks().clear());
        assertEquals(1, fryer.taskCount());
    }

    // ---- yardımcılar ----

    private static KitchenStation station(int capacity, String... taskIds) {
        KitchenStation station = new KitchenStation(StationType.FRYER, capacity);
        for (String id : taskIds) {
            station.enqueue(task(id));
        }
        return station;
    }

    private static KitchenTask task(String id) {
        return new KitchenTask(id, "ORD-" + id, 1, "Patates " + id, StationType.FRYER, 5);
    }

    private static List<String> ids(List<KitchenTask> tasks) {
        return tasks.stream().map(KitchenTask::taskId).toList();
    }

    private static void assertError(KitchenErrorCode code, Executable action) {
        var exception = assertThrows(KitchenOperationException.class, action);
        assertEquals(code, exception.getErrorCode());
    }
}
