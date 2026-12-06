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
        output.println("\nAPPROVE RECOVERY PLAN");
        output.println("Scenario: " + comparison.scenario().name()
                + " | Source revision: " + comparison.sourceSnapshot().revision());
        output.println("Every plan is measured against FIFO under the disruption; there is no single automatic winner.");
        for (int index = 0; index < options.size(); index++) {
            StrategyComparison option = options.get(index).getValue();
            RecoveryPlan plan = option.plan();
            output.printf(Locale.ROOT,
                    "%d) %s | average wait %+.2f min | table gap %+d min | last finish %+d min%n",
                    index + 1, options.get(index).getKey(), option.averageWaitChangeMinutes(),
                    option.maxTableSpreadChangeMinutes(), option.makespanChangeMinutes());
            output.println("   Reason: " + plan.recommendationReason());
            output.println("   Plan id: " + plan.planId() + " | Approval status: not approved");
        }
        output.println("0) Cancel");

        int selected = readSelection(input, output, options.size());
        if (selected < 0) {
            output.println("Input ended; the live kitchen was not changed.");
            return;
        }
        if (selected == 0) {
            output.println("No plan applied; the live kitchen was not changed.");
            return;
        }

        StrategyComparison choice = options.get(selected - 1).getValue();
        RecoveryPlan proposal = choice.plan();
        output.println("Selected: " + proposal.strategyName() + " | " + proposal.recommendationReason());
        output.println("This applies the selected station order together with the scenario disruption effect.");
        if (!readConfirmation(input, output)) {
            output.println("Approval not given; the live kitchen was not changed.");
            return;
        }

        try {
            RecoveryPlan applied = approvalService.approveAndApply(proposal);
            output.println("Plan approved and applied to the kitchen service: " + applied.planId());
        } catch (RuntimeException rejected) {
            output.println("Plan could not be applied: " + safeMessage(rejected));
            output.println("The kitchen service rejected the plan; run the rehearsal again with a fresh snapshot.");
        }
    }

    private int readSelection(Scanner input, PrintStream output, int optionCount) {
        while (true) {
            output.print("Choose the plan to apply: ");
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
            output.println("Enter a number from the list.");
        }
    }

    private boolean readConfirmation(Scanner input, PrintStream output) {
        while (true) {
            output.print("Apply to the live kitchen? (Y/N): ");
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
            output.println("Please enter Y (yes) or N (no).");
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
