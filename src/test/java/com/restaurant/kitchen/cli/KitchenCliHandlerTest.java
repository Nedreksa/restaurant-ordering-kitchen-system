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

        assertTrue(output.contains("=== KITCHEN BOARD | clock: minute 0 | revision: 3 ==="));
        assertTrue(output.contains("[FRYER] capacity 1 | running | active 0, waiting 3, ready 0"));
        assertTrue(output.contains("[GRILL] capacity 1"));
        assertTrue(output.contains("[OVEN] capacity 1") && output.contains("(no tasks)"));
        assertTrue(output.matches("(?s).*1\\s+F1\\s+ORD-1\\s+1\\s+French Fries\\s+8 min\\s+Queued.*"));
        assertTrue(output.contains("Meatballs [Hot Sauce]"), "The item row must show the add-on summary.");
        assertTrue(output.contains("Orders: ORD-1=PLACED ORD-2=PLACED ORD-3=PLACED"));
    }

    @Test
    void fullLifecycleThroughConsoleCommands() {
        KitchenFacade kitchen = new KitchenFacade();

        String output = run(kitchen, "d",
                "2", "F1", "2", "G1", "6", "8", "3", "G1", "3", "F1", "4", "ORD-1", "7", "ORD-1", "0");

        assertEquals(Optional.of(OrderStatus.DELIVERED), kitchen.getOrderStatus("ORD-1"));
        assertTrue(output.contains("OK: Task F1 started preparing."));
        assertTrue(output.contains("Time advanced 8 min"));
        assertTrue(output.contains("OK: Order ORD-1 delivered."));
        assertTrue(output.contains("Order ORD-1 history (now: DELIVERED)"));
        assertTrue(output.matches("(?s).*min 0\\s+PLACED\\s+-> PREPARING.*min 8\\s+PREPARING\\s+-> READY.*"));
    }

    @Test
    void errorsAreShownAndTheScreenKeepsRunning() {
        KitchenFacade kitchen = new KitchenFacade();

        String output = run(kitchen, "d", "4", "ORD-1", "2", "F2", "6", "abc", "7", "ORD-404", "x", "1", "0");

        assertTrue(output.contains("ERROR [INVALID_TRANSITION]"));
        assertTrue(output.contains("ERROR [STATION_UNAVAILABLE]"));
        assertTrue(output.contains("Invalid input: Minutes must be a whole number: abc"));
        assertTrue(output.contains("ERROR [UNKNOWN_ORDER]"));
        assertTrue(output.contains("Unknown choice: x"));
        assertTrue(output.contains("Left the kitchen screen."));
        assertEquals(Optional.of(OrderStatus.PLACED), kitchen.getOrderStatus("ORD-1"));
    }

    @Test
    void samplePlanShowsDiffSummaryAndUpdatesQueue() {
        KitchenFacade kitchen = new KitchenFacade();

        String output = run(kitchen, "d", "p", "0");

        assertTrue(output.contains("=== PLAN APPLIED: DEMO-PLAN-3 (Demo (fake plan)) ==="));
        assertTrue(output.contains("Scenario: FRYER out for 5 min (demo) | target: FRYER | remaining outage: 5 min"));
        assertTrue(output.contains("FRYER      [F1, F2, F3] -> [F2, F1, F3]  [NEW ORDER]"));
        assertTrue(output.contains("GRILL      [G1, G2, G3] -> [G2, G1, G3]  [NEW ORDER]"));
        assertTrue(output.contains("ORD-1: PLACED | new positions: G1@GRILL#2, F1@FRYER#2"));
        assertTrue(output.contains("[FRYER] capacity 1 | OUTAGE: 5 min left"));
        assertTrue(output.contains("Delayed (outage)"));
        KitchenSnapshot snapshot = kitchen.createSnapshot();
        assertEquals(List.of("F2", "F1", "F3"), snapshot.getStation(StationType.FRYER).orElseThrow()
                .queuedTasks().stream().map(KitchenTaskSnapshot::taskId).toList());
    }

    @Test
    void samePlanTwiceAndHistoryAreVisible() {
        KitchenFacade kitchen = new KitchenFacade();
        CommandKitchenOperations operations = new CommandKitchenOperations(kitchen);

        String output = run(kitchen, operations, "8", "d", "p", "d", "9", "0");

        assertTrue(output.contains("No recovery plan has been applied yet."));
        assertTrue(output.contains("ERROR [DUPLICATE_ORDER]"), "Demo data cannot be loaded twice.");
        assertTrue(output.contains("#1 OK   Apply recovery plan: DEMO-PLAN-3"));
    }

    @Test
    void endOfInputExitsWithoutClosingScanner() {
        KitchenFacade kitchen = new KitchenFacade();
        Scanner scanner = new Scanner(new ByteArrayInputStream("2\n".getBytes(StandardCharsets.UTF_8)),
                StandardCharsets.UTF_8);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        new KitchenCliHandler(kitchen).run(scanner, new PrintStream(bytes, true, StandardCharsets.UTF_8));

        assertTrue(bytes.toString(StandardCharsets.UTF_8).contains("Left the kitchen screen."));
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
