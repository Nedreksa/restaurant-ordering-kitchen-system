package com.restaurant.kitchen.cli;

import com.restaurant.common.ItemStatus;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.common.OrderStatus;
import com.restaurant.common.StationSnapshot;
import com.restaurant.common.StationType;
import com.restaurant.kitchen.command.CommandRecord;
import com.restaurant.kitchen.queue.RecoveryReport;
import com.restaurant.kitchen.state.OrderTransition;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mutfak konsolu için salt metin biçimlendirici. Girdi yalnızca değişmez görüntü ve
 * kayıtlardır; canlı mutfağı değiştirmez ve System.out kullanmaz.
 */
public final class KitchenBoardFormatter {

    private static final String ROW = " %-5s %-7s %-8s %-5s %-30s %-10s %s%n";

    private KitchenBoardFormatter() {
    }

    /**
     * Tüm istasyonları ayrı başlıklar altında tablo halinde listeler.
     * Satır: kuyruk sırası (aktiflerde "S" + slot), görev, sipariş, masa, ürün, kalan süre, durum.
     */
    public static String board(KitchenSnapshot snapshot, Map<String, OrderStatus> orderStatuses) {
        StringBuilder out = new StringBuilder();
        out.append(String.format("=== KITCHEN BOARD | clock: minute %d | revision: %d ===%n",
                snapshot.simulatedMinute(), snapshot.revision()));
        for (StationType type : StationType.values()) {
            StationSnapshot station = snapshot.stations().get(type);
            if (station == null) {
                continue;
            }
            out.append(System.lineSeparator()).append(stationHeader(station));
            int taskCount = station.activeTasks().size() + station.queuedTasks().size() + station.readyTasks().size();
            if (taskCount == 0) {
                out.append("  (no tasks)").append(System.lineSeparator());
                continue;
            }
            out.append(String.format(ROW, "Pos", "Task", "Order", "Table", "Item", "Left", "Status"));
            station.activeTasks().forEach(task -> out.append(row("S" + task.queuePosition(), task)));
            station.queuedTasks().forEach(task -> out.append(row(String.valueOf(task.queuePosition() + 1), task)));
            station.readyTasks().forEach(task -> out.append(row("-", task)));
        }
        out.append(System.lineSeparator()).append(orders(orderStatuses));
        return out.toString();
    }

    /** Siparişlerin güncel durum listesi. */
    public static String orders(Map<String, OrderStatus> orderStatuses) {
        if (orderStatuses.isEmpty()) {
            return "Orders: (no orders in the kitchen)" + System.lineSeparator();
        }
        StringBuilder out = new StringBuilder("Orders:");
        orderStatuses.forEach((id, status) -> out.append(' ').append(id).append('=').append(status));
        return out.append(System.lineSeparator()).toString();
    }

    /** Bir siparişin zaman sıralı durum geçiş geçmişi. */
    public static String history(String orderId, OrderStatus current, List<OrderTransition> transitions) {
        StringBuilder out = new StringBuilder(String.format("Order %s history (now: %s)%n", orderId, current));
        if (transitions.isEmpty()) {
            out.append("  No status transitions yet; the order was accepted as PLACED.").append(System.lineSeparator());
        }
        for (OrderTransition t : transitions) {
            out.append(String.format("  min %-4d %-9s -> %-9s %s%n", t.atMinute(), t.from(), t.to(), t.reason()));
        }
        return out.toString();
    }

    /**
     * Uygulanan kurtarma planının fark özeti: senaryo, istasyon başına eski → yeni sıra,
     * süresi değişen görevler ve etkilenen siparişlerin güncel durumu ile yeni sıraları.
     */
    public static String recoverySummary(RecoveryReport report, KitchenSnapshot after,
                                         Map<String, OrderStatus> orderStatuses) {
        StringBuilder out = new StringBuilder();
        out.append(String.format("=== PLAN APPLIED: %s (%s) ===%n", report.planId(), report.strategyName()));
        out.append(String.format("Scenario: %s | target: %s | remaining outage: %d min%n",
                report.scenarioName(), report.targetStation(), report.outageMinutes()));
        out.append("Queue order (before -> after):").append(System.lineSeparator());
        report.queueAfter().forEach((type, afterIds) -> {
            List<String> beforeIds = report.queueBefore().getOrDefault(type, List.of());
            if (beforeIds.isEmpty() && afterIds.isEmpty()) {
                return; // Bekleyen işi olmayan istasyon fark özetinde gösterilmez.
            }
            String mark = afterIds.equals(beforeIds) ? "unchanged" : "NEW ORDER";
            out.append(String.format("  %-10s %s -> %s  [%s]%n", type, beforeIds, afterIds, mark));
        });
        if (!report.remainingChanges().isEmpty()) {
            out.append("Tasks with updated time:").append(System.lineSeparator());
            report.remainingChanges().forEach((id, values) ->
                    out.append(String.format("  %s: %d min -> %d min%n", id, values.get(0), values.get(1))));
        }
        Map<String, String> positions = positions(after);
        List<String> affected = report.affectedOrderIds().isEmpty()
                ? List.copyOf(orderStatuses.keySet()) : report.affectedOrderIds();
        out.append("Affected orders:").append(System.lineSeparator());
        for (String orderId : affected) {
            out.append(String.format("  %s: %s | new positions: %s%n", orderId,
                    orderStatuses.getOrDefault(orderId, OrderStatus.PLACED),
                    positions.getOrDefault(orderId, "no waiting tasks")));
        }
        return out.toString();
    }

    /** Komut geçmişini sıra numarasıyla listeler. */
    public static String commandHistory(List<CommandRecord> records) {
        if (records.isEmpty()) {
            return "No commands have been run yet." + System.lineSeparator();
        }
        StringBuilder out = new StringBuilder("Command history:").append(System.lineSeparator());
        for (CommandRecord r : records) {
            out.append(String.format("  #%d %-4s %s%s%n", r.sequence(), r.success() ? "OK" : "ERROR",
                    r.description(), r.success() ? "" : " -> " + r.message()));
        }
        return out.toString();
    }

    private static String stationHeader(StationSnapshot station) {
        String state = station.operational() ? "running"
                : "OUTAGE: " + station.outageRemainingMinutes() + " min left";
        return String.format("[%s] capacity %d | %s | active %d, waiting %d, ready %d%n",
                station.stationType(), station.capacity(), state, station.activeTasks().size(),
                station.queuedTasks().size(), station.readyTasks().size());
    }

    private static String row(String position, KitchenTaskSnapshot task) {
        String remaining = task.status() == ItemStatus.READY
                ? "@" + task.readyAtMinute() + " min" : task.remainingMinutes() + " min";
        return String.format(ROW, position, task.taskId(), task.orderId(), task.tableNumber(),
                shorten(task.itemName(), 30), remaining, label(task));
    }

    private static String label(KitchenTaskSnapshot task) {
        return switch (task.status()) {
            case QUEUED -> "Queued";
            case DELAYED -> "Delayed (outage)";
            case IN_PROGRESS -> task.remainingMinutes() == 0 ? "Done, awaiting ready mark" : "In progress";
            case READY -> "Ready";
        };
    }

    private static Map<String, String> positions(KitchenSnapshot snapshot) {
        Map<String, String> result = new HashMap<>();
        for (StationType type : StationType.values()) {
            StationSnapshot station = snapshot.stations().get(type);
            if (station == null) {
                continue;
            }
            for (KitchenTaskSnapshot task : station.queuedTasks()) {
                result.merge(task.orderId(), task.taskId() + "@" + type + "#" + (task.queuePosition() + 1),
                        (a, b) -> a + ", " + b);
            }
        }
        return result;
    }

    private static String shorten(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "~";
    }
}
