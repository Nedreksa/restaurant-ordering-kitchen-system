package com.restaurant.simulation.cli;

import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.simulation.analyzer.ImpactAnalyzer;
import com.restaurant.simulation.analyzer.ImpactReport;
import com.restaurant.simulation.scenario.DemoKitchenSnapshots;
import com.restaurant.simulation.scenario.ScenarioCatalog;

import java.util.List;

/** Standalone task-07 demo, separate from the application's unimplemented Main menu. */
public final class ImpactAnalysisDemo {
    private ImpactAnalysisDemo() {
    }

    /** Prints impact candidates without modifying a kitchen or applying a plan. */
    public static void main(String[] args) {
        var snapshot = DemoKitchenSnapshots.disruptionExample();
        ImpactReport report = new ImpactAnalyzer().analyze(snapshot, ScenarioCatalog.presets().getFirst());
        System.out.println("REHEARSAL / IMPACT ANALYSIS: " + report.scenario().name());
        printTasks("Directly affected candidates", report.directlyAffectedTasks());
        printTasks("Other tasks of the same table/order", report.relatedTasks());
        printTasks("Unaffected preparation tasks", report.unaffectedTasks());
        System.out.println("Affected tables: " + report.affectedTableNumbers());
        System.out.println("This step does not compute delays or apply plans.");
    }

    private static void printTasks(String label, List<KitchenTaskSnapshot> tasks) {
        System.out.println(label + ": " + tasks.stream().map(KitchenTaskSnapshot::taskId).toList());
    }
}
