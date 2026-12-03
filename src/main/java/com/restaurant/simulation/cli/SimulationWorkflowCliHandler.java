package com.restaurant.simulation.cli;

import com.restaurant.simulation.engine.PlanComparisonResult;

import java.io.PrintStream;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Scanner;

/**
 * Composes a read-only rehearsal with the separate manager approval flow.
 * Kitchen writes remain behind {@link RecoveryPlanApprovalCliHandler}; this
 * workflow never edits a snapshot or submits a plan itself.
 */
public final class SimulationWorkflowCliHandler {
    private final SimulationCliHandler rehearsalHandler;
    private final RecoveryPlanApprovalCliHandler approvalHandler;

    public SimulationWorkflowCliHandler(SimulationCliHandler rehearsalHandler,
                                        RecoveryPlanApprovalCliHandler approvalHandler) {
        this.rehearsalHandler = Objects.requireNonNull(rehearsalHandler,
                "rehearsalHandler null olamaz.");
        this.approvalHandler = Objects.requireNonNull(approvalHandler,
                "approvalHandler null olamaz.");
    }

    /** Runs until the manager exits or input ends. The caller owns both streams. */
    public void run(Scanner input, PrintStream output) {
        Objects.requireNonNull(input, "input null olamaz.");
        Objects.requireNonNull(output, "output null olamaz.");

        while (true) {
            Optional<PlanComparisonResult> next = rehearsalHandler.runOneScenario(input, output);
            if (next.isEmpty()) {
                return;
            }

            PlanComparisonResult comparison = next.get();
            if (!comparison.impactReport().hasImpact()) {
                output.println("Bu görüntüde kurtarma planı uygulanmasını gerektiren bir etki yok.");
                output.println("Yalnızca prova yapıldı; canlı mutfak değiştirilmedi.");
                continue;
            }

            Boolean enterApproval = readApprovalChoice(input, output);
            if (enterApproval == null) {
                output.println("Girdi sonlandı; canlı mutfak değiştirilmedi.");
                return;
            }
            if (!enterApproval) {
                output.println("Yalnızca prova yapıldı; canlı mutfak değiştirilmedi.");
                continue;
            }

            approvalHandler.run(input, output, comparison);
        }
    }

    private Boolean readApprovalChoice(Scanner input, PrintStream output) {
        while (true) {
            output.print("Kurtarma planı seçip onaylama adımına geçilsin mi? (E/H): ");
            if (!input.hasNextLine()) {
                return null;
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
}
