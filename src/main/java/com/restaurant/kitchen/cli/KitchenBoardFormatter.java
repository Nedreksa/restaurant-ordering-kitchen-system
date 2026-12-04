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
        out.append(String.format("=== MUTFAK PANOSU | saat: %d. dk | revision: %d ===%n",
                snapshot.simulatedMinute(), snapshot.revision()));
        for (StationType type : StationType.values()) {
            StationSnapshot station = snapshot.stations().get(type);
            if (station == null) {
                continue;
            }
            out.append(System.lineSeparator()).append(stationHeader(station));
            int taskCount = station.activeTasks().size() + station.queuedTasks().size() + station.readyTasks().size();
            if (taskCount == 0) {
                out.append("  (görev yok)").append(System.lineSeparator());
                continue;
            }
            out.append(String.format(ROW, "Sıra", "Görev", "Sipariş", "Masa", "Ürün", "Kalan", "Durum"));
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
            return "Siparişler: (mutfakta sipariş yok)" + System.lineSeparator();
        }
        StringBuilder out = new StringBuilder("Siparişler:");
        orderStatuses.forEach((id, status) -> out.append(' ').append(id).append('=').append(status));
        return out.append(System.lineSeparator()).toString();
    }

    /** Bir siparişin zaman sıralı durum geçiş geçmişi. */
    public static String history(String orderId, OrderStatus current, List<OrderTransition> transitions) {
        StringBuilder out = new StringBuilder(String.format("Sipariş %s geçmişi (şu an: %s)%n", orderId, current));
        if (transitions.isEmpty()) {
            out.append("  Henüz durum geçişi yok; sipariş PLACED olarak kabul edildi.").append(System.lineSeparator());
        }
        for (OrderTransition t : transitions) {
            out.append(String.format("  dk %-4d %-9s -> %-9s %s%n", t.atMinute(), t.from(), t.to(), t.reason()));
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
        out.append(String.format("=== PLAN UYGULANDI: %s (%s) ===%n", report.planId(), report.strategyName()));
        out.append(String.format("Senaryo: %s | hedef: %s | kalan kesinti: %d dk%n",
                report.scenarioName(), report.targetStation(), report.outageMinutes()));
        out.append("Kuyruk sırası (önce -> sonra):").append(System.lineSeparator());
        report.queueAfter().forEach((type, afterIds) -> {
            List<String> beforeIds = report.queueBefore().getOrDefault(type, List.of());
            if (beforeIds.isEmpty() && afterIds.isEmpty()) {
                return; // Bekleyen işi olmayan istasyon fark özetinde gösterilmez.
            }
            String mark = afterIds.equals(beforeIds) ? "değişmedi" : "YENİ SIRA";
            out.append(String.format("  %-10s %s -> %s  [%s]%n", type, beforeIds, afterIds, mark));
        });
        if (!report.remainingChanges().isEmpty()) {
            out.append("Süresi güncellenen görevler:").append(System.lineSeparator());
            report.remainingChanges().forEach((id, values) ->
                    out.append(String.format("  %s: %d dk -> %d dk%n", id, values.get(0), values.get(1))));
        }
        Map<String, String> positions = positions(after);
        List<String> affected = report.affectedOrderIds().isEmpty()
                ? List.copyOf(orderStatuses.keySet()) : report.affectedOrderIds();
        out.append("Etkilenen siparişler:").append(System.lineSeparator());
        for (String orderId : affected) {
            out.append(String.format("  %s: %s | yeni sıralar: %s%n", orderId,
                    orderStatuses.getOrDefault(orderId, OrderStatus.PLACED),
                    positions.getOrDefault(orderId, "bekleyen görevi yok")));
        }
        return out.toString();
    }

    /** Komut geçmişini sıra numarasıyla listeler. */
    public static String commandHistory(List<CommandRecord> records) {
        if (records.isEmpty()) {
            return "Henüz komut çalıştırılmadı." + System.lineSeparator();
        }
        StringBuilder out = new StringBuilder("Komut geçmişi:").append(System.lineSeparator());
        for (CommandRecord r : records) {
            out.append(String.format("  #%d %-4s %s%s%n", r.sequence(), r.success() ? "OK" : "HATA",
                    r.description(), r.success() ? "" : " -> " + r.message()));
        }
        return out.toString();
    }

    private static String stationHeader(StationSnapshot station) {
        String state = station.operational() ? "çalışıyor"
                : "KESİNTİ: " + station.outageRemainingMinutes() + " dk kaldı";
        return String.format("[%s] kapasite %d | %s | aktif %d, bekleyen %d, hazır %d%n",
                station.stationType(), station.capacity(), state, station.activeTasks().size(),
                station.queuedTasks().size(), station.readyTasks().size());
    }

    private static String row(String position, KitchenTaskSnapshot task) {
        String remaining = task.status() == ItemStatus.READY
                ? "@" + task.readyAtMinute() + ". dk" : task.remainingMinutes() + " dk";
        return String.format(ROW, position, task.taskId(), task.orderId(), task.tableNumber(),
                shorten(task.itemName(), 30), remaining, label(task));
    }

    private static String label(KitchenTaskSnapshot task) {
        return switch (task.status()) {
            case QUEUED -> "Sırada";
            case DELAYED -> "Gecikmede (kesinti)";
            case IN_PROGRESS -> task.remainingMinutes() == 0 ? "Bitti, hazır onayı bekliyor" : "Hazırlanıyor";
            case READY -> "Hazır";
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
