package com.restaurant.kitchen.cli;

import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.common.OrderStatus;
import com.restaurant.common.StationType;
import com.restaurant.kitchen.command.CommandKitchenOperations;
import com.restaurant.kitchen.service.KitchenFacade;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.*;

class KitchenCliHandlerTest {

    @Test
    void boardListsEveryStationWithTaskRows() {
        KitchenFacade kitchen = new KitchenFacade();

        String output = run(kitchen, "d", "1", "0");

        assertTrue(output.contains("=== MUTFAK PANOSU | saat: 0. dk | revision: 3 ==="));
        assertTrue(output.contains("[FRYER] kapasite 1 | çalışıyor | aktif 0, bekleyen 3, hazır 0"));
        assertTrue(output.contains("[GRILL] kapasite 1"));
        assertTrue(output.contains("[OVEN] kapasite 1") && output.contains("(görev yok)"));
        assertTrue(output.matches("(?s).*1\\s+F1\\s+ORD-1\\s+1\\s+Patates Kızartması\\s+8 dk\\s+Sırada.*"));
        assertTrue(output.contains("Köfte [Acı Sos]"), "Ürün satırında eklenti özeti görünmeli.");
        assertTrue(output.contains("Siparişler: ORD-1=PLACED ORD-2=PLACED ORD-3=PLACED"));
    }

    @Test
    void fullLifecycleThroughConsoleCommands() {
        KitchenFacade kitchen = new KitchenFacade();

        String output = run(kitchen, "d",
                "2", "F1", "2", "G1", "6", "8", "3", "G1", "3", "F1", "4", "ORD-1", "7", "ORD-1", "0");

        assertEquals(Optional.of(OrderStatus.DELIVERED), kitchen.getOrderStatus("ORD-1"));
        assertTrue(output.contains("OK: Görev F1 hazırlanmaya başladı."));
        assertTrue(output.contains("Zaman 8 dk ilerledi"));
        assertTrue(output.contains("OK: Sipariş ORD-1 teslim edildi."));
        assertTrue(output.contains("Sipariş ORD-1 geçmişi (şu an: DELIVERED)"));
        assertTrue(output.matches("(?s).*dk 0\\s+PLACED\\s+-> PREPARING.*dk 8\\s+PREPARING\\s+-> READY.*"));
    }

    @Test
    void errorsAreShownAndTheScreenKeepsRunning() {
        KitchenFacade kitchen = new KitchenFacade();

        String output = run(kitchen, "d", "4", "ORD-1", "2", "F2", "6", "abc", "7", "ORD-404", "x", "1", "0");

        assertTrue(output.contains("HATA [INVALID_TRANSITION]"));
        assertTrue(output.contains("HATA [STATION_UNAVAILABLE]"));
        assertTrue(output.contains("Geçersiz giriş: Dakika tam sayı olmalıdır: abc"));
        assertTrue(output.contains("HATA [UNKNOWN_ORDER]"));
        assertTrue(output.contains("Bilinmeyen seçim: x"));
        assertTrue(output.contains("Mutfak ekranından çıkıldı."));
        assertEquals(Optional.of(OrderStatus.PLACED), kitchen.getOrderStatus("ORD-1"));
    }

    @Test
    void samplePlanShowsDiffSummaryAndUpdatesQueue() {
        KitchenFacade kitchen = new KitchenFacade();

        String output = run(kitchen, "d", "p", "0");

        assertTrue(output.contains("=== PLAN UYGULANDI: DEMO-PLAN-3 (Demo (sahte plan)) ==="));
        assertTrue(output.contains("Senaryo: FRYER 5 dk kapalı (demo) | hedef: FRYER | kalan kesinti: 5 dk"));
        assertTrue(output.contains("FRYER      [F1, F2, F3] -> [F2, F1, F3]  [YENİ SIRA]"));
        assertTrue(output.contains("GRILL      [G1, G2, G3] -> [G2, G1, G3]  [YENİ SIRA]"));
        assertTrue(output.contains("ORD-1: PLACED | yeni sıralar: G1@GRILL#2, F1@FRYER#2"));
        assertTrue(output.contains("[FRYER] kapasite 1 | KESİNTİ: 5 dk kaldı"));
        assertTrue(output.contains("Gecikmede (kesinti)"));
        KitchenSnapshot snapshot = kitchen.createSnapshot();
        assertEquals(List.of("F2", "F1", "F3"), snapshot.getStation(StationType.FRYER).orElseThrow()
                .queuedTasks().stream().map(KitchenTaskSnapshot::taskId).toList());
    }

    @Test
    void samePlanTwiceAndHistoryAreVisible() {
        KitchenFacade kitchen = new KitchenFacade();
        CommandKitchenOperations operations = new CommandKitchenOperations(kitchen);

        String output = run(kitchen, operations, "8", "d", "p", "d", "9", "0");

        assertTrue(output.contains("Henüz kurtarma planı uygulanmadı."));
        assertTrue(output.contains("HATA [DUPLICATE_ORDER]"), "Demo verisi ikinci kez yüklenemez.");
        assertTrue(output.contains("#1 OK   Kurtarma planını uygula: DEMO-PLAN-3"));
    }

    @Test
    void endOfInputExitsWithoutClosingScanner() {
        KitchenFacade kitchen = new KitchenFacade();
        Scanner scanner = new Scanner(new ByteArrayInputStream("2\n".getBytes(StandardCharsets.UTF_8)),
                StandardCharsets.UTF_8);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        new KitchenCliHandler(kitchen).run(scanner, new PrintStream(bytes, true, StandardCharsets.UTF_8));

        assertTrue(bytes.toString(StandardCharsets.UTF_8).contains("Mutfak ekranından çıkıldı."));
        assertFalse(scanner.hasNextLine());
        assertDoesNotThrow(() -> scanner.hasNext(), "Scanner kapatılmamalı.");
    }

    private static String run(KitchenFacade kitchen, String... lines) {
        return run(kitchen, new CommandKitchenOperations(kitchen), lines);
    }

    private static String run(KitchenFacade kitchen, CommandKitchenOperations operations, String... lines) {
        String script = String.join("\n", lines) + "\n";
        Scanner scanner = new Scanner(new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)),
                StandardCharsets.UTF_8);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        new KitchenCliHandler(kitchen, operations).run(scanner, new PrintStream(bytes, true, StandardCharsets.UTF_8));
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
