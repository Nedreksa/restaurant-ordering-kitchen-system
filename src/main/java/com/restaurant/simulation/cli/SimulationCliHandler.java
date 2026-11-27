package com.restaurant.simulation.cli;

import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.simulation.analyzer.ImpactAnalyzer;
import com.restaurant.simulation.analyzer.DisruptionImpactEstimator;
import com.restaurant.simulation.analyzer.DisruptionComparison;
import com.restaurant.simulation.scenario.ScenarioCatalog;
import com.restaurant.simulation.scenario.ScenarioExample;

import java.io.PrintStream;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Scanner;
import java.util.function.Supplier;

/** Read-only scenario selection and response guidance; never applies a kitchen plan. */
public final class SimulationCliHandler {
    private final Supplier<KitchenSnapshot> snapshots;
    private final ImpactAnalyzer analyzer = new ImpactAnalyzer();
    private final DisruptionImpactEstimator impactEstimator = new DisruptionImpactEstimator();
    private final List<ScenarioExample> examples = ScenarioCatalog.examples();

    /**
     * Main can pass kitchenService::createSnapshot; the standalone demo passes a
     * fixture supplier. The handler can read snapshots but cannot mutate the service.
     */
    public SimulationCliHandler(Supplier<KitchenSnapshot> snapshots) {
        this.snapshots = Objects.requireNonNull(snapshots, "Snapshot sağlayıcısı null olamaz.");
    }

    /** Runs until 0 or end-of-input. The caller owns and closes both streams. */
    public void run(Scanner input, PrintStream output) {
        Objects.requireNonNull(input, "input null olamaz.");
        Objects.requireNonNull(output, "output null olamaz.");
        while (true) {
            printMenu(output);
            if (!input.hasNextLine()) {
                return;
            }
            int choice;
            try {
                choice = Integer.parseInt(input.nextLine().trim());
            } catch (NumberFormatException invalidInput) {
                output.println("Listeden geçerli bir numara seçin.");
                continue;
            }
            if (choice == 0) {
                return;
            }
            if (choice < 1 || choice > examples.size()) {
                output.println("Listeden geçerli bir numara seçin.");
                continue;
            }
            try {
                printAnalysis(examples.get(choice - 1), output);
            } catch (IllegalArgumentException invalidSnapshot) {
                output.println("Prova oluşturulamadı: " + invalidSnapshot.getMessage());
            }
        }
    }

    private void printMenu(PrintStream output) {
        output.println("\nPROVA VE AKSAKLIK SENARYOLARI");
        for (int i = 0; i < examples.size(); i++) {
            output.println((i + 1) + ") " + examples.get(i).scenario().name());
        }
        output.println("0) Geri dön");
        output.print("Senaryo seçin: ");
    }

    private void printAnalysis(ScenarioExample example, PrintStream output) {
        var snapshot = snapshots.get();
        var report = analyzer.analyze(snapshot, example.scenario());
        var comparison = impactEstimator.compare(snapshot, example.scenario());
        output.println("\nSENARYO: " + example.scenario().name());
        output.println("Sorun: " + example.problem());
        output.printf(Locale.ROOT, "İstasyon: %s | Örnek kesinti: %d dk | Süre çarpanı: %.2f%n",
                example.scenario().targetStation(), example.scenario().outageMinutes(),
                example.scenario().loadMultiplier());
        output.println("Model varsayımı: " + example.modelAssumption());
        printTasks("Doğrudan etki adayları", report.directlyAffectedTasks(), output);
        printTasks("Aynı masa/siparişin diğer işleri", report.relatedTasks(), output);
        printTasks("Etkilenmeyen hazırlık işleri", report.unaffectedTasks(), output);
        printEstimates(comparison, output);
        if (report.hasImpact()) {
            output.println("Etkilenen masalar: " + report.affectedTableNumbers());
            output.println("Önerilen ilk adım: " + example.immediateAction());
            output.println("Toparlanma hedefi: " + example.recoveryFocus());
            output.println("Kararın ödünleşimi: " + example.tradeOff());
        } else {
            output.println("Bu görüntüde hedef istasyonda etkilenecek hazırlık işi yok.");
            output.println("Önerilen ilk adım: Canlı kuyruğa müdahale etme; yeni durum oluşursa yeniden prova yap.");
        }
        output.println("Bu prova tahmin ve öneri sunar; canlı kuyruğu değiştirmez.");
    }

    private void printEstimates(DisruptionComparison comparison, PrintStream output) {
        output.println("Tahmini sipariş tamamlanması: şu andan sonra kalan dakika (FIFO sıra korunur).");
        output.println("Etki adayı olmak, siparişin mutlaka geciktiği anlamına gelmez; en geç biten ürün belirleyicidir.");
        output.println("Sipariş | Mevcut FIFO | Senaryolu FIFO | Ek gecikme");
        var delays = comparison.delayMinutesByOrder();
        for (var id : comparison.baseline().waitTimesByOrder().keySet().stream().sorted().toList()) {
            output.printf(Locale.ROOT, "%s | %d dk | %d dk | %+d dk%n", id,
                    comparison.baseline().waitTimesByOrder().get(id),
                    comparison.disrupted().waitTimesByOrder().get(id), delays.get(id));
        }
        output.printf(Locale.ROOT, "Ortalama kalan tamamlanma: %.2f -> %.2f dk%n",
                comparison.baseline().averageWaitMinutes(), comparison.disrupted().averageWaitMinutes());
        output.printf("En büyük masa içi hazır olma farkı: %d -> %d dk%n",
                comparison.baseline().maxTableSpreadMinutes(), comparison.disrupted().maxTableSpreadMinutes());
        output.println("Tahmin; hazır işler alınır alınmaz sıradaki hazırlığın başladığını varsayar. Hazır ürünlerin geçmişi masa farkına dahildir.");
    }

    private void printTasks(String label, List<KitchenTaskSnapshot> tasks, PrintStream output) {
        output.println(label + " (" + tasks.size() + "):");
        for (var task : tasks) {
            output.printf("  %s | Masa %d | %s | %s | %s%n",
                    task.taskId(), task.tableNumber(), task.itemName(), task.stationType(), task.status());
        }
    }
}
