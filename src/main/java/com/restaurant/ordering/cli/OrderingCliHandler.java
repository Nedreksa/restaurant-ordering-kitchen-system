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

/**
 * Console UI for the menu and ordering flow. It only does input/output and input validation;
 * business logic lives in {@link ShoppingCart} and {@link OrderingService}. Invalid input never
 * crashes the application.
 */
public final class OrderingCliHandler {

    private static final int MAX_QUANTITY = 99;
    private static final int MAX_TABLE = 999;

    private final BufferedReader in;
    private final PrintStream out;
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
        this.in = in;
        this.out = out;
        this.catalog = catalog;
        this.service = service;
    }

    /** Main loop; exits on "0" or when the input ends. */
    public void run() {
        out.println("=== Restaurant Ordering ===");
        while (true) {
            printMainMenu();
            String choice = prompt("Your choice: ");
            if (choice == null || choice.equals("0")) {
                out.println("Goodbye.");
                return;
            }
            try {
                switch (choice) {
                    case "1" -> showMenu();
                    case "2" -> addToCart();
                    case "3" -> editCart();
                    case "4" -> confirmOrder();
                    case "5" -> queryStatus();
                    default -> out.println("Invalid choice: " + choice);
                }
            } catch (InputEndedException e) {
                out.println("Input ended.");
                return;
            } catch (KitchenOperationException | IllegalArgumentException e) {
                out.println("Error: " + e.getMessage());
            }
        }
    }

    private void printMainMenu() {
        out.println();
        out.println("1) List menu  2) Add item to cart  3) Edit cart  4) Confirm order"
                + "  5) Order status  0) Exit");
    }

    private void showMenu() {
        List<MenuItem> items = catalog.getItems();
        for (int i = 0; i < items.size(); i++) {
            MenuItem m = items.get(i);
            out.printf("%2d) %-20s %8s TL  %2d min  [%s]  %s%n", i + 1, m.getName(), m.getPrice(),
                    m.getPrepTimeMinutes(), m.getStationType(), m.getDescription());
        }
    }

    private void addToCart() {
        showMenu();
        int idx = readInt("Item no: ", 1, catalog.getItems().size());
        MenuItem item = catalog.getItems().get(idx - 1);
        List<AddOnOption> addOns = catalog.getAddOns();
        while (true) {
            for (int i = 0; i < addOns.size(); i++) {
                out.println("  " + (i + 1) + ") " + addOns.get(i).label());
            }
            int a = readInt("Add-on no (0 = done): ", 0, addOns.size());
            if (a == 0) {
                break;
            }
            item = addOns.get(a - 1).applyTo(item);
            out.println("  Now: " + item.getDescription() + " = " + item.getPrice() + " TL");
        }
        int qty = readInt("Quantity: ", 1, MAX_QUANTITY);
        String note = prompt("Item note (optional): ");
        cart.addItem(item, qty, note);
        out.println("Added to cart.");
    }

    private void editCart() {
        printCart();
        if (cart.isEmpty()) {
            return;
        }
        String op = prompt("(r) remove line, (u) update quantity, Enter to go back: ");
        if (op == null || op.isBlank()) {
            return;
        }
        if (op.equalsIgnoreCase("r")) {
            cart.removeItem(readInt("Line no: ", 1, cart.getLines().size()) - 1);
        } else if (op.equalsIgnoreCase("u")) {
            int line = readInt("Line no: ", 1, cart.getLines().size());
            cart.updateQuantity(line - 1, readInt("New quantity: ", 1, MAX_QUANTITY));
        } else {
            out.println("Invalid choice.");
            return;
        }
        printCart();
    }

    private void printCart() {
        if (cart.isEmpty()) {
            out.println("Cart is empty.");
            return;
        }
        List<CartLine> lines = cart.getLines();
        for (int i = 0; i < lines.size(); i++) {
            CartLine l = lines.get(i);
            out.println((i + 1) + ") " + l.quantity() + "x " + l.menuItem().getName() + " ["
                    + l.menuItem().getDescription() + "] " + l.menuItem().getPrice() + " TL"
                    + (l.notes().isEmpty() ? "" : " - note: " + l.notes()));
        }
        out.println("Total: " + cart.total() + " TL");
    }

    private void confirmOrder() {
        if (cart.isEmpty()) {
            out.println("Cart is empty, add items first.");
            return;
        }
        printCart();
        int table = readInt("Table no: ", 1, MAX_TABLE);
        String notes = prompt("Order note (optional): ");
        String urgent = prompt("Urgent? (y/n): ");
        boolean high = urgent != null && urgent.equalsIgnoreCase("y");
        Order order = service.placeOrder(cart, table, notes, high ? OrderPriority.HIGH : OrderPriority.NORMAL);
        out.println("Order placed. ID: " + order.orderId() + " | Total: " + order.totalPrice() + " TL");
    }

    private void queryStatus() {
        String id = prompt("Order ID: ");
        if (id == null || id.isBlank()) {
            out.println("ID must not be empty.");
            return;
        }
        out.println(service.getStatus(id.strip())
                .map(s -> "Status: " + s)
                .orElse("Order not found."));
    }

    private int readInt(String message, int min, int max) {
        while (true) {
            String raw = prompt(message);
            if (raw == null) {
                throw new InputEndedException();
            }
            try {
                int v = Integer.parseInt(raw.strip());
                if (v >= min && v <= max) {
                    return v;
                }
                out.println("Please enter a value between " + min + " and " + max + ".");
            } catch (NumberFormatException e) {
                out.println("Not a number: " + raw);
            }
        }
    }

    private String prompt(String message) {
        out.print(message);
        out.flush();
        try {
            String line = in.readLine();
            return line == null ? null : line.strip();
        } catch (IOException e) {
            return null;
        }
    }

    private static final class InputEndedException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
