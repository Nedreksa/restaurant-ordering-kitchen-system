package com.restaurant.simulation.engine;

import com.restaurant.common.ItemStatus;
import com.restaurant.common.KitchenTaskSnapshot;

import java.util.Objects;

/**
 * Times relative to the snapshot, in whole minutes. For an active task, start is
 * the resumption of its remaining work, not its historical initial start.
 * READY has an unknown start (null) and a historical end offset at or before 0.
 */
public record TaskTiming(KitchenTaskSnapshot task, Integer startOffsetMinutes, int endOffsetMinutes) {
    public TaskTiming {
        Objects.requireNonNull(task, "task null olamaz.");
        if (task.status() == ItemStatus.READY) {
            if (startOffsetMinutes != null || endOffsetMinutes > 0) {
                throw new IllegalArgumentException("A ready task cannot have an invented past start or a finish in the future.");
            }
        } else if (startOffsetMinutes == null || startOffsetMinutes < 0 || endOffsetMinutes < startOffsetMinutes) {
            throw new IllegalArgumentException("The preparation time range is invalid.");
        }
    }
}
