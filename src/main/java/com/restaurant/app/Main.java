package com.restaurant.app;

import com.restaurant.common.KitchenOperationException;
import com.restaurant.common.Order;
import com.restaurant.kitchen.cli.KitchenCliHandler;
import com.restaurant.kitchen.command.CommandKitchenOperations;
import com.restaurant.kitchen.service.KitchenFacade;
import com.restaurant.ordering.builder.OrderDirector;
import com.restaurant.ordering.cli.OrderingCliHandler;
import com.restaurant.ordering.menu.MenuCatalog;
import com.restaurant.ordering.service.OrderingService;
import com.restaurant.simulation.cli.RecoveryPlanApprovalCliHandler;
import com.restaurant.simulation.cli.SimulationCliHandler;
import com.restaurant.simulation.cli.SimulationWorkflowCliHandler;
import com.restaurant.simulation.engine.RecoveryPlanApprovalService;

import java.io.PrintStream;
import java.util.List;
import java.util.Scanner;

/** Application composition root and top-level console menu. */
public final class Main {

    private Main() { }

    /** Starts one in-memory restaurant session. */
    public static void main(String[] args) {
        try (Scanner input = new Scanner(System.in)) {
            run(input, System.out);
        }
    }

    /** Package-private session entry point for deterministic application integration tests. */
    static void run(Scanner input, PrintStream output) {
        KitchenFacade kitchen = new KitchenFacade();
        MenuCatalog catalog = new MenuCatalog();
        OrderingService orderingService = new OrderingService(kitchen);
        CommandKitchenOperations kitchenOperations = new CommandKitchenOperations(kitchen);

        OrderingCliHandler ordering = new OrderingCliHandler(catalog, orderingService);
        KitchenCliHandler kitchenScreen = new KitchenCliHandler(kitchen, kitchenOperations, false);
        SimulationCliHandler rehearsal = new SimulationCliHandler(kitchen::createSnapshot);
        RecoveryPlanApprovalCliHandler approval = new RecoveryPlanApprovalCliHandler(
                new RecoveryPlanApprovalService(kitchen));
        SimulationWorkflowCliHandler managerScreen = new SimulationWorkflowCliHandler(rehearsal, approval);
        OrderDirector orderDirector = new OrderDirector(catalog);

        boolean demoOrdersLoaded = false;
        output.println("Restaurant Ordering & Kitchen Management System");
        while (true) {
            printMainMenu(output);
            if (!input.hasNextLine()) {
                output.println("Session ended.");
                return;
            }

            String choice = input.nextLine().trim();
            try {
                switch (choice) {
                    case "1" -> ordering.run(input, output);
                    case "2" -> kitchenScreen.run(input, output);
                    case "3" -> managerScreen.run(input, output);
                    case "4" -> {
                        if (demoOrdersLoaded) {
                            output.println("Presentation orders are already loaded in this session.");
                        } else {
                            demoOrdersLoaded = loadPresentationOrders(orderDirector, orderingService, output);
                        }
                    }
                    case "0" -> {
                        output.println("Session closed. In-memory kitchen state has been cleared.");
                        return;
                    }
                    default -> output.println("Choose 1, 2, 3, 4 or 0.");
                }
            } catch (KitchenOperationException | IllegalArgumentException failure) {
                output.println("Operation could not be completed: " + failure.getMessage());
            }
        }
    }

    private static void printMainMenu(PrintStream output) {
        output.println("""

                --- RESTAURANT WORKSPACES ---
                1) Customer ordering
                2) Kitchen operations
                3) Manager rehearsal and recovery
                4) Load presentation orders (once per session)
                0) Exit
                """);
        output.print("Choose a workspace: ");
        output.flush();
    }

    private static boolean loadPresentationOrders(OrderDirector director, OrderingService ordering,
                                                  PrintStream output) {
        List<Order> orders = director.demoOrders();
        int submitted = 0;
        try {
            for (Order order : orders) {
                ordering.submit(order);
                submitted++;
                output.printf("Loaded table %d order %s | %s TL%n",
                        order.tableNumber(), order.orderId(), order.totalPrice());
            }
            output.println("Presentation orders are in the live kitchen. Open Kitchen operations to see task IDs,");
            output.println("or open Manager rehearsal to compare disruption and recovery plans.");
            return true;
        } catch (KitchenOperationException | IllegalArgumentException failure) {
            output.println("Loaded " + submitted + " of " + orders.size()
                    + " presentation orders before the error: " + failure.getMessage());
            return false;
        }
    }
}
