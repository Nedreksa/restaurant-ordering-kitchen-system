package com.restaurant.simulation.engine;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.KitchenSnapshot;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Immutable FIFO forecast. Waits are remaining completion times, not order ages. */
public record DurationEstimate(
        KitchenSnapshot sourceSnapshot,
        Optional<DisruptionScenario> scenario,
        List<TaskTiming> tasks,
        Map<String, Integer> waitTimesByOrder,
        Map<Integer, Integer> waitTimesByTable,
        double averageWaitMinutes,
        int maxTableSpreadMinutes,
        int makespanMinutes
) {
    public DurationEstimate {
        Objects.requireNonNull(sourceSnapshot, "sourceSnapshot null olamaz.");
        Objects.requireNonNull(scenario, "scenario null olamaz; normal tahmin için Optional.empty kullanın.");
        tasks = List.copyOf(tasks);
        waitTimesByOrder = Map.copyOf(waitTimesByOrder);
        waitTimesByTable = Map.copyOf(waitTimesByTable);
        if (!Double.isFinite(averageWaitMinutes)
                || averageWaitMinutes < 0 || maxTableSpreadMinutes < 0 || makespanMinutes < 0) {
            throw new IllegalArgumentException("Tahmin sürümü, zamanı veya metrikleri geçersiz.");
        }
    }

    /** Revision of the immutable state used for this forecast. */
    public long sourceRevision() {
        return sourceSnapshot.revision();
    }

    /** Logical minute used as offset zero. */
    public int simulatedMinute() {
        return sourceSnapshot.simulatedMinute();
    }
}
