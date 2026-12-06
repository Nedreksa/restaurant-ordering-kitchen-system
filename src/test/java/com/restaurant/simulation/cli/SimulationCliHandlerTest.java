package com.restaurant.simulation.cli;

import com.restaurant.common.KitchenSnapshot;
import com.restaurant.simulation.scenario.DemoKitchenSnapshots;
import com.restaurant.simulation.scenario.ScenarioCatalog;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

class SimulationCliHandlerTest {
    @Test
    void allowsAllSixScenariosAndExplainsEachResponseWithoutChangingTheKitchen() {
        var snapshot = DemoKitchenSnapshots.presentationExample();
        var reads = new AtomicInteger();
        String output = run("1\n2\n3\n4\n5\n6\n0\n", () -> {
            reads.incrementAndGet();
            return snapshot;
        });
        assertEquals(6, reads.get());
        for (var example : ScenarioCatalog.examples()) {
            assertTrue(output.contains("SCENARIO: " + example.scenario().name()));
            assertTrue(output.contains("Suggested first step: " + example.immediateAction()));
            assertTrue(output.contains("Recovery goal: " + example.recoveryFocus()));
            assertTrue(output.contains("Model assumption: " + example.modelAssumption()));
        }
        assertEquals(DemoKitchenSnapshots.presentationExample(), snapshot);
        assertTrue(output.contains("the live queue is never changed"));
        assertTrue(output.contains("ORD-1 | 8 min | 13 min | +5 min"));
        assertTrue(output.contains("Average remaining completion: 8.60 -> 10.60 min"));
    }

    @Test
    void invalidChoicesDoNotReadOrChangeTheKitchenAndTheUserCanRetry() {
        var reads = new AtomicInteger();
        String output = run("abc\n-1\n7\n2147483648\n\n6\n0\n", () -> {
            reads.incrementAndGet();
            return DemoKitchenSnapshots.presentationExample();
        });
        assertEquals(1, reads.get());
        assertTrue(output.contains("Choose a valid number from the list."));
        assertTrue(output.contains("SCENARIO: Fryer reopens but cannot return to its old speed"));
    }

    @Test
    void emptyKitchenDoesNotReceiveInapplicableOutageInstructions() {
        String output = run("1\n0\n", this::emptyKitchen);
        assertTrue(output.contains("target station has no preparation task to affect"));
        assertTrue(output.contains("do not touch the live queue"));
        assertFalse(output.contains(ScenarioCatalog.examples().getFirst().immediateAction()));
        assertFalse(output.contains("Recovery goal:"));
    }

    @Test
    void readsAFreshSnapshotForEachSelectedScenario() {
        var reads = new AtomicInteger();
        String output = run("1\n1\n0\n", () -> reads.getAndIncrement() == 0
                ? emptyKitchen() : DemoKitchenSnapshots.presentationExample());
        assertEquals(2, reads.get());
        assertTrue(output.contains("do not touch the live queue"));
        assertTrue(output.contains(ScenarioCatalog.examples().getFirst().immediateAction()));
    }

    @Test
    void exitAndEndOfInputDoNotReadTheKitchenOrCloseCallerStreams() {
        var input = new Scanner("0\nSONRA\n");
        var bytes = new ByteArrayOutputStream();
        var output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        var handler = new SimulationCliHandler(() -> {
            fail("No snapshot should be read without a selected scenario.");
            return null;
        });
        handler.run(input, output);
        assertEquals("SONRA", input.nextLine());
        handler.run(new Scanner(""), output);
        output.println("CALLER-STILL-OWNS-OUTPUT");
        assertTrue(bytes.toString(StandardCharsets.UTF_8).contains("CALLER-STILL-OWNS-OUTPUT"));
    }

    @Test
    void explainsRejectedSnapshotAndLetsTheUserReturnToTheMenu() {
        String output = run("1\n0\n", () -> {
            throw new IllegalArgumentException("Example inconsistent snapshot");
        });
        assertTrue(output.contains("Rehearsal could not be created: Example inconsistent snapshot"));
        assertFalse(output.contains("Suggested first step:"));
    }

    private KitchenSnapshot emptyKitchen() {
        return new KitchenSnapshot(LocalDateTime.of(2026, 11, 27, 12, 0), Map.of(), 0, 0);
    }

    private String run(String commands, Supplier<KitchenSnapshot> snapshots) {
        var bytes = new ByteArrayOutputStream();
        var output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        new SimulationCliHandler(snapshots).run(new Scanner(commands), output);
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
