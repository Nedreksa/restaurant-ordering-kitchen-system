package com.restaurant.app;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies the composition root connects customer ordering, recovery, and the live kitchen. */
class MainWorkflowIntegrationTest {
    @Test
    void customerOrderAndApprovedRecoveryUseOneSharedApplicationSession() {
        String input = String.join("\n",
                "1",                 // customer ordering workspace
                "2", "2", "1", "0", // add cheeseburger with extra cheese
                "1", "integration note",
                "4", "4", "integration order", "n", // confirm for table 4
                "0",                 // return to main menu
                "4",                 // load multi-station presentation orders
                "3", "1", "y",     // rehearse a fryer outage and continue
                "1", "y",           // select a recovery strategy and confirm it
                "0",                 // leave manager workspace
                "2", "8", "1",     // inspect recovery summary and live kitchen board
                "0", "0") + "\n"; // leave kitchen and close the session

        var captured = new ByteArrayOutputStream();
        try (var output = new PrintStream(captured, true, StandardCharsets.UTF_8);
             var scanner = new Scanner(input)) {
            Main.run(scanner, output);
        }
        String transcript = captured.toString(StandardCharsets.UTF_8);

        assertAll("one Main session must connect the real application modules",
                () -> assertTrue(transcript.contains("Order placed. ID:"),
                        "the customer workspace must submit its order"),
                () -> assertTrue(transcript.contains("Loaded table 1 order"),
                        "presentation orders must be submitted through the application flow"),
                () -> assertTrue(transcript.contains("SCENARIO: Fryer out of service for 5 minutes"),
                        "the manager must rehearse a real disruption against the live kitchen snapshot"),
                () -> assertTrue(transcript.contains("This rehearsal is read-only"),
                        "rehearsal must explain that it does not write to the kitchen"),
                () -> assertTrue(transcript.contains("Plan approved and applied to the kitchen service:"),
                        "an explicit manager confirmation must apply the selected plan"),
                () -> assertTrue(transcript.contains("=== PLAN APPLIED:"),
                        "the kitchen workspace must report the applied plan"),
                () -> assertTrue(transcript.contains("OUTAGE: 5 min left"),
                        "the kitchen board must reflect the approved outage on the shared service"),
                () -> assertTrue(transcript.contains("Cheeseburger"),
                        "the customer order must be created in the composed session"),
                () -> assertTrue(transcript.contains("Extra Cheese"),
                        "the selected Decorator add-on must be reflected in the order"));

        String orderMarker = "Order placed. ID: ";
        int orderIdStart = transcript.indexOf(orderMarker) + orderMarker.length();
        int orderIdEnd = transcript.indexOf(" | Total:", orderIdStart);
        String customerOrderId = transcript.substring(orderIdStart, orderIdEnd);
        int finalBoardStart = transcript.lastIndexOf("=== KITCHEN BOARD |");
        assertTrue(finalBoardStart >= 0, "the test must reach the live kitchen board");
        assertTrue(transcript.substring(finalBoardStart).contains(customerOrderId + "=PLACED"),
                "the exact customer order ID must be visible in the final board from the shared kitchen");
    }
}
