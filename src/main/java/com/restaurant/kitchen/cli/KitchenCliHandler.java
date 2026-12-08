package com.restaurant.kitchen.cli;

import com.restaurant.common.KitchenOperationException;
import com.restaurant.common.Order;
import com.restaurant.common.RecoveryPlan;
import com.restaurant.kitchen.command.CommandKitchenOperations;
import com.restaurant.kitchen.service.KitchenFacade;

import java.io.PrintStream;
import java.util.Objects;
import java.util.Optional;
import java.util.Scanner;

/**
 * Mutfak çalışanı ekranı (konsol). İstasyon panosunu gösterir ve durum ilerletme
 * komutlarını {@link CommandKitchenOperations} (Command kalıbı) üzerinden çalıştırır.
 *
 * <p>Okumalar {@link KitchenFacade} görüntülerinden yapılır; tüm değişiklikler komutla geçer.
 * Scanner'ı çağıran oluşturur ve bu sınıf kapatmaz. Kullanıcı hataları yakalanıp gösterilir;
 * ekran çalışmaya devam eder. Giriş biterse (EOF) menüden çıkılır.</p>
 */
public final class KitchenCliHandler {

    private static final String MENU = """

            --- KITCHEN SCREEN ---
            1) Station board
            2) Start a task
            3) Mark a task ready
            4) Deliver an order
            5) Cancel an order
            6) Advance time
            7) Order history
            8) Last recovery plan summary
            9) Command history
            0) Exit
            """;

    private final KitchenFacade kitchen;
    private final CommandKitchenOperations operations;
    private final boolean developmentActionsEnabled;

    public KitchenCliHandler(KitchenFacade kitchen) {
        this(kitchen, new CommandKitchenOperations(kitchen), true);
    }

    /**
     * @param kitchen    okuma için canlı mutfak
     * @param operations aynı mutfağa bağlı komut yüzeyi (Main diğer modüllere de bunu verebilir)
     */
    public KitchenCliHandler(KitchenFacade kitchen, CommandKitchenOperations operations) {
        this(kitchen, operations, true);
    }

    /**
     * Creates the kitchen screen, optionally exposing the standalone demo-only commands.
     * The integrated application should disable those commands so simulated/fake data
     * cannot accidentally be written into its live kitchen.
     */
    public KitchenCliHandler(KitchenFacade kitchen, CommandKitchenOperations operations,
                             boolean developmentActionsEnabled) {
        this.kitchen = Objects.requireNonNull(kitchen, "kitchen null olamaz.");
        this.operations = Objects.requireNonNull(operations, "operations null olamaz.");
        this.developmentActionsEnabled = developmentActionsEnabled;
    }

    /** Menüyü 0 seçilene veya giriş bitene kadar çalıştırır. */
    public void run(Scanner input, PrintStream output) {
        Objects.requireNonNull(input, "input null olamaz.");
        Objects.requireNonNull(output, "output null olamaz.");
        while (true) {
            printMenu(output);
            Optional<String> choice = readLine(input);
            if (choice.isEmpty() || choice.get().equals("0")) {
                output.println("Left the kitchen screen.");
                return;
            }
            try {
                handle(choice.get(), input, output);
            } catch (KitchenOperationException e) {
                output.println("ERROR [" + e.getErrorCode() + "]: " + e.getMessage());
            } catch (IllegalArgumentException e) {
                output.println("Invalid input: " + e.getMessage());
            }
        }
    }

    private void handle(String choice, Scanner input, PrintStream output) {
        switch (choice.toLowerCase()) {
            case "1" -> showBoard(output);
            case "2" -> ask(input, output, "Task id: ")
                    .ifPresent(id -> afterAction(output, operations.startTask(id)));
            case "3" -> ask(input, output, "Task id: ")
                    .ifPresent(id -> afterAction(output, operations.completeTask(id)));
            case "4" -> ask(input, output, "Order id: ")
                    .ifPresent(id -> afterAction(output, operations.deliverOrder(id)));
            case "5" -> ask(input, output, "Order id: ")
                    .ifPresent(id -> afterAction(output, operations.cancelOrder(id)));
            case "6" -> ask(input, output, "How many minutes: ")
                    .ifPresent(text -> afterAction(output, operations.advanceMinutes(parseMinutes(text))));
            case "7" -> ask(input, output, "Order id: ").ifPresent(id -> showHistory(output, id));
            case "8" -> showRecoverySummary(output);
            case "9" -> output.print(KitchenBoardFormatter.commandHistory(operations.commandHistory()));
            case "d" -> {
                if (developmentActionsEnabled) {
                    loadDemo(output);
                } else {
                    output.println("Unknown choice: " + choice);
                }
            }
            case "p" -> {
                if (developmentActionsEnabled) {
                    applySamplePlan(output);
                } else {
                    output.println("Unknown choice: " + choice);
                }
            }
            default -> output.println("Unknown choice: " + choice);
        }
    }

    private void printMenu(PrintStream output) {
        output.print(MENU);
        if (developmentActionsEnabled) {
            output.println("d) Load demo orders (development)");
            output.println("p) Apply sample approved plan (development)");
        }
        output.print("Choice: ");
    }

    private void showBoard(PrintStream output) {
        output.print(KitchenBoardFormatter.board(kitchen.createSnapshot(), kitchen.orderStatuses()));
    }

    private void afterAction(PrintStream output, String message) {
        output.println("OK: " + message);
        showBoard(output);
    }

    private void showHistory(PrintStream output, String orderId) {
        var transitions = kitchen.orderHistory(orderId); // bilinmeyen siparişte UNKNOWN_ORDER
        output.print(KitchenBoardFormatter.history(orderId.strip(),
                kitchen.getOrderStatus(orderId).orElseThrow(), transitions));
    }

    private void showRecoverySummary(PrintStream output) {
        kitchen.lastRecoveryReport().ifPresentOrElse(
                report -> output.print(KitchenBoardFormatter.recoverySummary(
                        report, kitchen.createSnapshot(), kitchen.orderStatuses())),
                () -> output.println("No recovery plan has been applied yet."));
    }

    private void loadDemo(PrintStream output) {
        int loaded = 0;
        for (Order order : KitchenDemoData.guideOrders()) {
            operations.submitOrder(order);
            loaded++;
        }
        output.println("OK: " + loaded + " demo orders sent to the kitchen.");
        showBoard(output);
    }

    private void applySamplePlan(PrintStream output) {
        RecoveryPlan plan = KitchenDemoData.sampleApprovedPlan(kitchen.createSnapshot());
        operations.applyRecoveryPlan(plan);
        showRecoverySummary(output);
        showBoard(output);
    }

    private static Optional<String> ask(Scanner input, PrintStream output, String prompt) {
        output.print(prompt);
        Optional<String> value = readLine(input);
        if (value.isEmpty()) {
            output.println();
        }
        return value;
    }

    private static Optional<String> readLine(Scanner input) {
        if (!input.hasNextLine()) {
            return Optional.empty();
        }
        return Optional.of(input.nextLine().strip());
    }

    private static int parseMinutes(String text) {
        try {
            return Integer.parseInt(text.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Minutes must be a whole number: " + text);
        }
    }
}
