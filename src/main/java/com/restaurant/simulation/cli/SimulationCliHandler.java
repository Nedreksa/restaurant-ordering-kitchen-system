package com.restaurant.simulation.cli;

import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.common.PlannedTaskEntry;
import com.restaurant.common.StationType;
import com.restaurant.simulation.engine.PlanComparisonResult;
import com.restaurant.simulation.engine.RecoverySimulationEngine;
import com.restaurant.simulation.engine.StrategyComparison;
import com.restaurant.simulation.scenario.ScenarioCatalog;
import com.restaurant.simulation.scenario.ScenarioExample;
import com.restaurant.simulation.strategy.LoadBalancingRecoveryStrategy;
import com.restaurant.simulation.strategy.RecoveryPlanningStrategy;
import com.restaurant.simulation.strategy.TableSyncRecoveryStrategy;

import java.io.PrintStream;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Scanner;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Read-only rehearsal menu for comparing disruption and recovery strategies. */
public final class SimulationCliHandler {
    private final Supplier<KitchenSnapshot> snapshots;
    private final RecoverySimulationEngine simulationEngine;
    private final List<ScenarioExample> examples = ScenarioCatalog.examples();

    /** Uses the two shipped recovery strategies for the standalone demo. */
    public SimulationCliHandler(Supplier<KitchenSnapshot> snapshots) {
        this(snapshots, List.of(new TableSyncRecoveryStrategy(), new LoadBalancingRecoveryStrategy()));
    }

    /** Allows callers to supply the strategies available in their application composition. */
    public SimulationCliHandler(Supplier<KitchenSnapshot> snapshots,
                                 List<RecoveryPlanningStrategy> strategies) {
        this(snapshots, new RecoverySimulationEngine(strategies));
    }

    /** Allows dependency injection of a configured simulation engine. */
    public SimulationCliHandler(Supplier<KitchenSnapshot> snapshots,
                                 RecoverySimulationEngine simulationEngine) {
        this.snapshots = Objects.requireNonNull(snapshots, "Snapshot sağlayıcısı null olamaz.");
        this.simulationEngine = Objects.requireNonNull(simulationEngine, "simulationEngine null olamaz.");
    }

    /** Runs until 0 or end-of-input. The caller owns and closes both streams. */
    public void run(Scanner input, PrintStream output) {
        Objects.requireNonNull(input, "input null olamaz.");
        Objects.requireNonNull(output, "output null olamaz.");
        while (runOneScenario(input, output).isPresent()) {
            // A manager workflow can instead consume each comparison and decide
            // whether to enter the separate, explicit approval boundary.
        }
    }

    /**
     * Runs the read-only menu until it produces one comparison or the manager
     * exits/ends input. This lets an application compose rehearsal with an
     * approval flow without giving this handler any kitchen write dependency.
     */
    public Optional<PlanComparisonResult> runOneScenario(Scanner input, PrintStream output) {
        Objects.requireNonNull(input, "input null olamaz.");
        Objects.requireNonNull(output, "output null olamaz.");
        while (true) {
            printMenu(output);
            if (!input.hasNextLine()) {
                return Optional.empty();
            }
            int choice;
            try {
                choice = Integer.parseInt(input.nextLine().trim());
            } catch (NumberFormatException invalidInput) {
                output.println("Listeden geçerli bir numara seçin.");
                continue;
            }
            if (choice == 0) {
                return Optional.empty();
            }
            if (choice < 1 || choice > examples.size()) {
                output.println("Listeden geçerli bir numara seçin.");
                continue;
            }
            try {
                ScenarioExample example = examples.get(choice - 1);
                KitchenSnapshot snapshot = Objects.requireNonNull(snapshots.get(), "Snapshot sağlayıcısı null döndü.");
                PlanComparisonResult result = simulationEngine.compare(snapshot, example.scenario());
                printAnalysis(example, result, output);
                return Optional.of(result);
            } catch (IllegalArgumentException | ArithmeticException | IllegalStateException invalidRehearsal) {
                output.println("Prova oluşturulamadı: " + invalidRehearsal.getMessage());
                output.println("Bu menü canlı mutfağa yazmaz; güncel durumla yeniden deneyin.");
            }
        }
    }

    private void printMenu(PrintStream output) {
        output.println("\nPROVA VE KURTARMA PLANI KARŞILAŞTIRMASI");
        for (int i = 0; i < examples.size(); i++) {
            output.println((i + 1) + ") " + examples.get(i).scenario().name());
        }
        output.println("0) Geri dön");
        output.print("Senaryo seçin: ");
    }

    private void printAnalysis(ScenarioExample example, PlanComparisonResult result, PrintStream output) {
        var report = result.impactReport();

        output.println("\nSENARYO: " + result.scenario().name());
        output.println("Sorun: " + example.problem());
        output.printf(Locale.ROOT, "İstasyon: %s | Örnek kesinti: %d dk | Süre çarpanı: %.2f%n",
                result.scenario().targetStation(), result.scenario().outageMinutes(), result.scenario().loadMultiplier());
        output.println("Model varsayımı: " + example.modelAssumption());
        output.println("Snapshot revision: " + result.sourceSnapshot().revision());
        printTasks("Doğrudan etki adayları", report.directlyAffectedTasks(), output);
        printTasks("Aynı masa/siparişin diğer işleri", report.relatedTasks(), output);
        printTasks("Etkilenmeyen hazırlık işleri", report.unaffectedTasks(), output);
        printEstimates(result, output);
        printStrategies(result, output);
        if (report.hasImpact()) {
            output.println("Etkilenen masalar: " + report.affectedTableNumbers());
            output.println("Önerilen ilk adım: " + example.immediateAction());
            output.println("Toparlanma hedefi: " + example.recoveryFocus());
            output.println("Kararın ödünleşimi: " + example.tradeOff());
        } else {
            output.println("Bu görüntüde hedef istasyonda etkilenecek hazırlık işi yok.");
            output.println("Önerilen ilk adım: Canlı kuyruğa müdahale etme; yeni durum oluşursa yeniden prova yap.");
        }
        output.println("Bu prova salt okunurdur; planlar onaysızdır ve canlı kuyruk değiştirilmez.");
    }

    private void printEstimates(PlanComparisonResult result, PrintStream output) {
        output.println("\nFIFO KARŞILAŞTIRMASI");
        output.println("Tahminler snapshot anından sonraki kalan tamamlanma dakikalarıdır; FIFO sırası korunur.");
        output.println("Sipariş | Normal FIFO | Aksaklıkta FIFO | Ek gecikme");
        for (String orderId : result.normalFifo().waitTimesByOrder().keySet().stream().sorted().toList()) {
            int normal = result.normalFifo().waitTimesByOrder().get(orderId);
            int disrupted = result.disruptedFifo().waitTimesByOrder().get(orderId);
            output.printf("%s | %d dk | %d dk | %+d dk%n", orderId, normal, disrupted,
                    Math.subtractExact(disrupted, normal));
        }
        output.printf(Locale.ROOT, "Ortalama kalan tamamlanma: %.2f -> %.2f dk%n",
                result.normalFifo().averageWaitMinutes(), result.disruptedFifo().averageWaitMinutes());
        output.printf("En büyük masa içi hazır olma farkı: %d -> %d dk%n",
                result.normalFifo().maxTableSpreadMinutes(), result.disruptedFifo().maxTableSpreadMinutes());
        output.printf("Son işin bitişi: %d -> %d dk%n",
                result.normalFifo().makespanMinutes(), result.disruptedFifo().makespanMinutes());
        output.println("Tahmin; hazır işler alınır alınmaz sıradaki hazırlığın başladığını varsayar.");
    }

    private void printStrategies(PlanComparisonResult result, PrintStream output) {
        output.println("\nKURTARMA STRATEJİLERİ (her fark aksaklıkta FIFO'ya göredir)");
        int index = 1;
        for (Map.Entry<String, StrategyComparison> entry : result.strategies().entrySet()) {
            StrategyComparison comparison = entry.getValue();
            output.printf(Locale.ROOT,
                    "%d) %s | ortalama bekleme %+.2f dk | masa farkı %+d dk | son bitiş %+d dk%n",
                    index++, entry.getKey(), comparison.averageWaitChangeMinutes(),
                    comparison.maxTableSpreadChangeMinutes(), comparison.makespanChangeMinutes());
            output.println("   Gerekçe: " + comparison.plan().recommendationReason());
            output.println("   Sipariş farkları (strateji − FIFO): " + comparison.orderWaitChangeMinutes());
            output.println("   Masa farkları (strateji − FIFO): " + comparison.tableWaitChangeMinutes());
            printQueueChanges(result.sourceSnapshot(), comparison, output);
        }
        output.println("Negatif fark ilgili metriğin azaldığını, pozitif fark arttığını gösterir.");
        output.println("Ortalama bekleme ve masa senkronizasyonu farklı hedeflerdir; tek bir otomatik kazanan yoktur.");
    }

    private void printQueueChanges(KitchenSnapshot snapshot, StrategyComparison comparison, PrintStream output) {
        Map<StationType, List<PlannedTaskEntry>> plannedByStation = comparison.plan().plannedTasks().stream()
                .collect(Collectors.groupingBy(PlannedTaskEntry::stationType, TreeMap::new,
                        Collectors.collectingAndThen(Collectors.toList(), tasks -> tasks.stream()
                                .sorted(Comparator.comparingInt(PlannedTaskEntry::newQueuePosition)).toList())));
        for (StationType station : StationType.values()) {
            List<PlannedTaskEntry> planned = plannedByStation.getOrDefault(station, List.of());
            if (planned.isEmpty()) {
                continue;
            }
            List<String> original = snapshot.stations().get(station).queuedTasks().stream()
                    .map(KitchenTaskSnapshot::taskId).toList();
            List<String> reordered = planned.stream().map(PlannedTaskEntry::taskId).toList();
            output.printf("   %s kuyruğu: %s -> %s%n", station, original, reordered);
        }
    }

    private void printTasks(String label, List<KitchenTaskSnapshot> tasks, PrintStream output) {
        output.println(label + " (" + tasks.size() + "):");
        for (KitchenTaskSnapshot task : tasks) {
            output.printf("  %s | Masa %d | %s | %s | %s%n",
                    task.taskId(), task.tableNumber(), task.itemName(), task.stationType(), task.status());
        }
    }
}
