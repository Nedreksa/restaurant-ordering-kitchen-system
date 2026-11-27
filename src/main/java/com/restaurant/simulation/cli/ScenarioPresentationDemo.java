package com.restaurant.simulation.cli;

import com.restaurant.simulation.scenario.DemoKitchenSnapshots;

import java.util.Scanner;

/** Interactive demo for all six scenarios; independent of the main application. */
public final class ScenarioPresentationDemo {
    private ScenarioPresentationDemo() {
    }

    /** Starts the read-only presentation menu with a five-station demo kitchen. */
    public static void main(String[] args) {
        try (var input = new Scanner(System.in)) {
            new SimulationCliHandler(DemoKitchenSnapshots::presentationExample).run(input, System.out);
        }
    }
}
