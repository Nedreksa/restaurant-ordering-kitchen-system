package com.restaurant.ordering.cli;

import com.restaurant.common.KitchenOperationException;
import com.restaurant.common.MenuItem;
import com.restaurant.common.Order;
import com.restaurant.common.OrderPriority;
import com.restaurant.ordering.cart.CartLine;
import com.restaurant.ordering.cart.ShoppingCart;
import com.restaurant.ordering.menu.AddOnOption;
import com.restaurant.ordering.menu.MenuCatalog;
import com.restaurant.ordering.service.OrderingService;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.util.List;
import java.util.Objects;
import java.util.Scanner;

/**
 * Console UI for the menu and ordering flow. It only does input/output and input validation;
 * business logic lives in {@link ShoppingCart} and {@link OrderingService}. Invalid input never
 * crashes the application.
 */
public final class OrderingCliHandler {

    private static final int MAX_QUANTITY = 99;
    private static final int MAX_TABLE = 999;

    @FunctionalInterface
    private interface LineInput {
        String readLine();
    }

    private final BufferedReader legacyInput;
    private final PrintStream legacyOutput;
    private final MenuCatalog catalog;
    private final OrderingService service;
    private final ShoppingCart cart = new ShoppingCart();

    /**
     * @param in      input source
     * @param out     output stream
     * @param catalog menu catalog
     * @param service ordering service
     */
    public OrderingCliHandler(BufferedReader in, PrintStream out, MenuCatalog catalog, OrderingService service) {
        this.legacyInput = Objects.requireNonNull(in, "in must not be null.");
        this.legacyOutput = Objects.requireNonNull(out, "out must not be null.");
        this.catalog = Objects.requireNonNull(catalog, "catalog must not be null.");
        this.service = Objects.requireNonNull(service, "service must not be null.");
    }

    /** Constructor for an application that supplies one shared input scanner at run time. */
    public OrderingCliHandler(MenuCatalog catalog, OrderingService service) {
        this.legacyInput = null;
        this.legacyOutput = null;
        this.catalog = Objects.requireNonNull(catalog, "catalog must not be null.");
        this.service = Objects.requireNonNull(service, "service must not be null.");
    }

    /** Main loop for the standalone demo; exits on "0" or when the input ends. */
    public void run() {
        if (legacyInput == null) {
            throw new IllegalStateException("Use run(Scanner, PrintStream) when no legacy input was supplied.");
        }
        run(() -> {
            try {
                return legacyInput.readLine();
            } catch (IOException e) {
                return null;
            }
        }, legacyOutput);
    }

    /** Runs this screen with the caller-owned scanner, returning to the caller when 0 is selected. */
    public void run(Scanner input, PrintStream output) {
        Objects.requireNonNull(input, "input must not be null.");
        Objects.requireNonNull(output, "output must not be null.");
        run(() -> input.hasNextLine() ? input.nextLine() : null, output);
    }

    private void run(LineInput input, PrintStream output) {
        output.println("=== Restaurant Ordering ===");
        while (true) {
            printMainMenu(output);
            String choice = prompt(input, output, "Your choice: ");
            if (choice == null || choice.equals("0")) {
                output.println("Returning to the application menu.");
                return;
            }
            try {
                switch (choice) {
                    case "1" -> showMenu(output);
                    case "2" -> addToCart(input, output);
                    case "3" -> editCart(input, output);
                    case "4" -> confirmOrder(input, output);
                    case "5" -> queryStatus(input, output);
                    default -> output.println("Invalid choice: " + choice);
                }
            } catch (InputEndedException e) {
                output.println("Input ended.");
                return;
            } catch (KitchenOperationException | IllegalArgumentException e) {
                output.println("Error: " + e.getMessage());
            }
        }
    }

    private void printMainMenu(PrintStream output) {
        output.println();
        output.println("1) List menu  2) Add item to cart  3) Edit cart  4) Confirm order"
                + "  5) Order status  0) Back");
    }

    private void showMenu(PrintStream output) {
        List<MenuItem> items = catalog.getItems();
        for (int i = 0; i < items.size(); i++) {
            MenuItem m = items.get(i);
            output.printf("%2d) %-20s %8s TL  %2d min  [%s]  %s%n", i + 1, m.getName(), m.getPrice(),
                    m.getPrepTimeMinutes(), m.getStationType(), m.getDescription());
        }
    }

    private void addToCart(LineInput input, PrintStream output) {
        showMenu(output);
        int idx = readInt(input, output, "Item no: ", 1, catalog.getItems().size());
        MenuItem item = catalog.getItems().get(idx - 1);
        List<AddOnOption> addOns = catalog.getAddOns();
        while (true) {
            for (int i = 0; i < addOns.size(); i++) {
                output.println("  " + (i + 1) + ") " + addOns.get(i).label());
            }
            int a = readInt(input, output, "Add-on no (0 = done): ", 0, addOns.size());
            if (a == 0) {
                break;
            }
            item = addOns.get(a - 1).applyTo(item);
            output.println("  Now: " + item.getDescription() + " = " + item.getPrice() + " TL");
        }
        int qty = readInt(input, output, "Quantity: ", 1, MAX_QUANTITY);
        String note = prompt(input, output, "Item note (optional): ");
        cart.addItem(item, qty, note);
        output.println("Added to cart.");
    }

    private void editCart(LineInput input, PrintStream output) {
        printCart(output);
        if (cart.isEmpty()) {
            return;
        }
        String op = prompt(input, output, "(r) remove line, (u) update quantity, Enter to go back: ");
        if (op == null || op.isBlank()) {
            return;
        }
        if (op.equalsIgnoreCase("r")) {
            cart.removeItem(readInt(input, output, "Line no: ", 1, cart.getLines().size()) - 1);
        } else if (op.equalsIgnoreCase("u")) {
            int line = readInt(input, output, "Line no: ", 1, cart.getLines().size());
            cart.updateQuantity(line - 1, readInt(input, output, "New quantity: ", 1, MAX_QUANTITY));
        } else {
            output.println("Invalid choice.");
            return;
        }
        printCart(output);
    }

    private void printCart(PrintStream output) {
        if (cart.isEmpty()) {
            output.println("Cart is empty.");
            return;
        }
        List<CartLine> lines = cart.getLines();
        for (int i = 0; i < lines.size(); i++) {
            CartLine l = lines.get(i);
            output.println((i + 1) + ") " + l.quantity() + "x " + l.menuItem().getName() + " ["
                    + l.menuItem().getDescription() + "] " + l.menuItem().getPrice() + " TL"
                    + (l.notes().isEmpty() ? "" : " - note: " + l.notes()));
        }
        output.println("Total: " + cart.total() + " TL");
    }

    private void confirmOrder(LineInput input, PrintStream output) {
        if (cart.isEmpty()) {
            output.println("Cart is empty, add items first.");
            return;
        }
        printCart(output);
        int table = readInt(input, output, "Table no: ", 1, MAX_TABLE);
        String notes = prompt(input, output, "Order note (optional): ");
        String urgent = prompt(input, output, "Urgent? (y/n): ");
        boolean high = urgent != null && urgent.equalsIgnoreCase("y");
        Order order = service.placeOrder(cart, table, notes, high ? OrderPriority.HIGH : OrderPriority.NORMAL);
        output.println("Order placed. ID: " + order.orderId() + " | Total: " + order.totalPrice() + " TL");
    }

    private void queryStatus(LineInput input, PrintStream output) {
        String id = prompt(input, output, "Order ID: ");
        if (id == null || id.isBlank()) {
            output.println("ID must not be empty.");
            return;
        }
        output.println(service.getStatus(id.strip())
                .map(s -> "Status: " + s)
                .orElse("Order not found."));
    }

    private int readInt(LineInput input, PrintStream output, String message, int min, int max) {
        while (true) {
            String raw = prompt(input, output, message);
            if (raw == null) {
                throw new InputEndedException();
            }
            try {
                int v = Integer.parseInt(raw.strip());
                if (v >= min && v <= max) {
                    return v;
                }
                output.println("Please enter a value between " + min + " and " + max + ".");
            } catch (NumberFormatException e) {
                output.println("Not a number: " + raw);
            }
        }
    }

    private static String prompt(LineInput input, PrintStream output, String message) {
        output.print(message);
        output.flush();
        String line = input.readLine();
        return line == null ? null : line.strip();
    }

    private static final class InputEndedException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
