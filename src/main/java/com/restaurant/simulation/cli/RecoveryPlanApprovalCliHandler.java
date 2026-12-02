package com.restaurant.simulation.cli;

import com.restaurant.common.RecoveryPlan;
import com.restaurant.simulation.engine.PlanComparisonResult;
import com.restaurant.simulation.engine.RecoveryPlanApprovalService;
import com.restaurant.simulation.engine.StrategyComparison;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Scanner;

/** Explicit manager choice and confirmation flow for applying one rehearsal plan. */
public final class RecoveryPlanApprovalCliHandler {
    private final RecoveryPlanApprovalService approvalService;

    public RecoveryPlanApprovalCliHandler(RecoveryPlanApprovalService approvalService) {
        this.approvalService = Objects.requireNonNull(approvalService, "approvalService null olamaz.");
    }

    /**
     * Presents plans from one comparison. No kitchen write occurs unless the
     * manager chooses a listed strategy and explicitly confirms the final prompt.
     */
    public void run(Scanner input, PrintStream output, PlanComparisonResult comparison) {
        Objects.requireNonNull(input, "input null olamaz.");
        Objects.requireNonNull(output, "output null olamaz.");
        Objects.requireNonNull(comparison, "comparison null olamaz.");

        List<Map.Entry<String, StrategyComparison>> options = new ArrayList<>(comparison.strategies().entrySet());
        output.println("\nKURTARMA PLANINI ONAYLA");
        output.println("Senaryo: " + comparison.scenario().name()
                + " | Kaynak revision: " + comparison.sourceSnapshot().revision());
        output.println("Her plan aksaklıkta FIFO'ya göre ölçülmüştür; tek bir otomatik kazanan yoktur.");
        for (int index = 0; index < options.size(); index++) {
            StrategyComparison option = options.get(index).getValue();
            RecoveryPlan plan = option.plan();
            output.printf(Locale.ROOT,
                    "%d) %s | ortalama bekleme %+.2f dk | masa farkı %+d dk | son bitiş %+d dk%n",
                    index + 1, options.get(index).getKey(), option.averageWaitChangeMinutes(),
                    option.maxTableSpreadChangeMinutes(), option.makespanChangeMinutes());
            output.println("   Gerekçe: " + plan.recommendationReason());
            output.println("   Plan kimliği: " + plan.planId() + " | Onay durumu: onaysız");
        }
        output.println("0) Vazgeç");

        int selected = readSelection(input, output, options.size());
        if (selected < 0) {
            output.println("Girdi sonlandı; canlı mutfak değiştirilmedi.");
            return;
        }
        if (selected == 0) {
            output.println("Plan uygulanmadı; canlı mutfak değiştirilmedi.");
            return;
        }

        StrategyComparison choice = options.get(selected - 1).getValue();
        RecoveryPlan proposal = choice.plan();
        output.println("Seçim: " + proposal.strategyName() + " | " + proposal.recommendationReason());
        output.println("Bu işlem seçilen istasyon sırasını ve senaryodaki aksaklık etkisini birlikte uygular.");
        if (!readConfirmation(input, output)) {
            output.println("Onay verilmedi; canlı mutfak değiştirilmedi.");
            return;
        }

        try {
            RecoveryPlan applied = approvalService.approveAndApply(proposal);
            output.println("Plan onaylandı ve mutfak servisine uygulandı: " + applied.planId());
        } catch (RuntimeException rejected) {
            output.println("Plan uygulanamadı: " + safeMessage(rejected));
            output.println("Mutfak servisi planı reddetti; güncel snapshot ile tekrar prova yapın.");
        }
    }

    private int readSelection(Scanner input, PrintStream output, int optionCount) {
        while (true) {
            output.print("Uygulanacak planı seçin: ");
            if (!input.hasNextLine()) {
                return -1;
            }
            String value = input.nextLine().trim();
            try {
                int selected = Integer.parseInt(value);
                if (selected >= 0 && selected <= optionCount) {
                    return selected;
                }
            } catch (NumberFormatException ignored) {
                // Retry below; malformed console input must not terminate the workflow.
            }
            output.println("Listede bulunan bir numara girin.");
        }
    }

    private boolean readConfirmation(Scanner input, PrintStream output) {
        while (true) {
            output.print("Canlı mutfağa uygula? (E/H): ");
            if (!input.hasNextLine()) {
                return false;
            }
            String answer = input.nextLine().trim().toLowerCase(Locale.ROOT);
            if (answer.equals("e") || answer.equals("evet") || answer.equals("y") || answer.equals("yes")) {
                return true;
            }
            if (answer.equals("h") || answer.equals("hayır") || answer.equals("hayir")
                    || answer.equals("n") || answer.equals("no")) {
                return false;
            }
            output.println("Lütfen E (evet) veya H (hayır) girin.");
        }
    }

    private static String safeMessage(RuntimeException failure) {
        String message = failure.getMessage();
        if (message == null || message.isBlank()) {
            return failure.getClass().getSimpleName();
        }
        return message;
    }
}
