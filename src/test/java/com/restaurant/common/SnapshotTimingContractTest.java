package com.restaurant.common;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SnapshotTimingContractTest {
    private final StationType fryer = StationType.FRYER;
    private final LocalDateTime capturedAt = LocalDateTime.of(2026, 11, 27, 12, 0);

    @Test
    void retainsImmutableReadyHistoryAndExplicitClockAndRevision() {
        var readyTasks = new ArrayList<>(List.of(task("R", ItemStatus.READY, 0, 0, 4)));
        var station = new StationSnapshot(fryer, true, 1, List.of(), List.of(), 0, readyTasks);
        var snapshot = new KitchenSnapshot(capturedAt, Map.of(fryer, station), 12, 10);
        readyTasks.clear();
        assertEquals(4, station.readyTasks().getFirst().readyAtMinute());
        assertEquals(12, snapshot.revision());
        assertEquals(10, snapshot.simulatedMinute());
        assertThrows(UnsupportedOperationException.class, () -> station.readyTasks().clear());
    }

    @Test
    void rejectsMissingOrFutureReadyTimeAndInvalidClockMetadata() {
        assertThrows(IllegalArgumentException.class, () -> task("R", ItemStatus.READY, 0, 0, null));
        assertThrows(IllegalArgumentException.class, () -> task("R", ItemStatus.READY, 2, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> task("Q", ItemStatus.QUEUED, 2, 0, 0));
        var station = new StationSnapshot(fryer, true, 1, List.of(), List.of(), 0,
                List.of(task("R", ItemStatus.READY, 0, 0, 11)));
        assertThrows(IllegalArgumentException.class, () -> new KitchenSnapshot(capturedAt, Map.of(fryer, station), 0, 10));
        assertThrows(IllegalArgumentException.class, () -> new KitchenSnapshot(capturedAt, Map.of(), -1, 0));
        assertThrows(IllegalArgumentException.class, () -> new KitchenSnapshot(capturedAt, Map.of(), 0, -1));
    }

    @Test
    void acceptsCompletedActiveCookingButRejectsZeroDurationWaitingWork() {
        assertEquals(0, task("A", ItemStatus.IN_PROGRESS, 0, 0, null).remainingMinutes());
        assertThrows(IllegalArgumentException.class, () -> task("Q", ItemStatus.QUEUED, 0, 0, null));
        assertThrows(IllegalArgumentException.class, () -> task("D", ItemStatus.DELAYED, 0, 0, null));
    }

    @Test
    void rejectsCapacityOverflowAndInconsistentOperationalFlag() {
        var active = List.of(task("A", ItemStatus.IN_PROGRESS, 1, 0, null), task("B", ItemStatus.IN_PROGRESS, 2, 1, null));
        assertThrows(IllegalArgumentException.class, () -> new StationSnapshot(fryer, true, 1, List.of(), active, 0, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new StationSnapshot(fryer, true, 1, List.of(), List.of(), 5, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new StationSnapshot(fryer, false, 1, List.of(), List.of(), 0, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new StationSnapshot(fryer, false, 1, List.of(), List.of(), -1, List.of()));
    }

    @Test
    void rejectsDuplicateOrMissingQueuePositionsAndWrongListStatus() {
        var a = task("A", ItemStatus.QUEUED, 1, 0, null);
        var duplicatePosition = task("B", ItemStatus.QUEUED, 1, 0, null);
        var hole = task("B", ItemStatus.QUEUED, 1, 2, null);
        assertThrows(IllegalArgumentException.class, () -> new StationSnapshot(fryer, true, 1,
                List.of(a, duplicatePosition), List.of(), 0, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new StationSnapshot(fryer, true, 1,
                List.of(a, hole), List.of(), 0, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new StationSnapshot(fryer, true, 1,
                List.of(), List.of(a), 0, List.of()));
    }

    @Test
    void rejectsIdentityDuplicatedAcrossStationsEvenWhenEachStationIsLocallyValid() {
        var first = new StationSnapshot(fryer, true, 1, List.of(task("DUP", ItemStatus.QUEUED, 1, 0, null)), List.of(), 0, List.of());
        var second = new StationSnapshot(StationType.GRILL, true, 1,
                List.of(new KitchenTaskSnapshot("DUP", "B", 2, "G", StationType.GRILL, ItemStatus.QUEUED, 1, 0, null)),
                List.of(), 0, List.of());
        assertThrows(IllegalArgumentException.class, () -> new KitchenSnapshot(capturedAt,
                Map.of(fryer, first, StationType.GRILL, second), 0, 0));
    }

    private KitchenTaskSnapshot task(String id, ItemStatus status, int remaining, int position, Integer readyAt) {
        return new KitchenTaskSnapshot(id, id, 1, id, fryer, status, remaining, position, readyAt);
    }
}
