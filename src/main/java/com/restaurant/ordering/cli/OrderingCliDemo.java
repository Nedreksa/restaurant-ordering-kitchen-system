package com.restaurant.ordering.cli;

import com.restaurant.ordering.menu.MenuCatalog;
import com.restaurant.ordering.service.InMemoryKitchenStub;
import com.restaurant.ordering.service.OrderingService;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/** Standalone ordering demo that runs against the stub kitchen, without Member 2's code. */
public final class OrderingCliDemo {

    private OrderingCliDemo() { }

    /** Demo entry point. */
    public static void main(String[] args) {
        OrderingService service = new OrderingService(new InMemoryKitchenStub(System.out));
        new OrderingCliHandler(new BufferedReader(new InputStreamReader(System.in)),
                System.out, new MenuCatalog(), service).run();
    }
}
