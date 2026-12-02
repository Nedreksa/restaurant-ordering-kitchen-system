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
            assertTrue(output.contains("SENARYO: " + example.scenario().name()));
            assertTrue(output.contains("Önerilen ilk adım: " + example.immediateAction()));
            assertTrue(output.contains("Toparlanma hedefi: " + example.recoveryFocus()));
            assertTrue(output.contains("Model varsayımı: " + example.modelAssumption()));
        }
        assertEquals(DemoKitchenSnapshots.presentationExample(), snapshot);
        assertTrue(output.contains("canlı kuyruk değiştirilmez"));
        assertTrue(output.contains("ORD-1 | 8 dk | 13 dk | +5 dk"));
        assertTrue(output.contains("Ortalama kalan tamamlanma: 8.60 -> 10.60 dk"));
    }

    @Test
    void invalidChoicesDoNotReadOrChangeTheKitchenAndTheUserCanRetry() {
        var reads = new AtomicInteger();
        String output = run("abc\n-1\n7\n2147483648\n\n6\n0\n", () -> {
            reads.incrementAndGet();
            return DemoKitchenSnapshots.presentationExample();
        });
        assertEquals(1, reads.get());
        assertTrue(output.contains("Listeden geçerli bir numara seçin."));
        assertTrue(output.contains("SENARYO: Fritöz açılıyor ama eski hızına dönemiyor"));
    }

    @Test
    void emptyKitchenDoesNotReceiveInapplicableOutageInstructions() {
        String output = run("1\n0\n", this::emptyKitchen);
        assertTrue(output.contains("hedef istasyonda etkilenecek hazırlık işi yok"));
        assertTrue(output.contains("Canlı kuyruğa müdahale etme"));
        assertFalse(output.contains(ScenarioCatalog.examples().getFirst().immediateAction()));
        assertFalse(output.contains("Toparlanma hedefi:"));
    }

    @Test
    void readsAFreshSnapshotForEachSelectedScenario() {
        var reads = new AtomicInteger();
        String output = run("1\n1\n0\n", () -> reads.getAndIncrement() == 0
                ? emptyKitchen() : DemoKitchenSnapshots.presentationExample());
        assertEquals(2, reads.get());
        assertTrue(output.contains("Canlı kuyruğa müdahale etme"));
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
            throw new IllegalArgumentException("Örnek tutarsız görüntü");
        });
        assertTrue(output.contains("Prova oluşturulamadı: Örnek tutarsız görüntü"));
        assertFalse(output.contains("Önerilen ilk adım:"));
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
