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
        System.out.println("PROVA / ETKİ ANALİZİ: " + report.scenario().name());
        printTasks("Doğrudan etki adayları", report.directlyAffectedTasks());
        printTasks("Aynı masa/siparişin diğer işleri", report.relatedTasks());
        printTasks("Etkilenmeyen hazırlık işleri", report.unaffectedTasks());
        System.out.println("Etkilenen masalar: " + report.affectedTableNumbers());
        System.out.println("Bu adım gecikme hesabı veya plan uygulaması yapmaz.");
    }

    private static void printTasks(String label, List<KitchenTaskSnapshot> tasks) {
        System.out.println(label + ": " + tasks.stream().map(KitchenTaskSnapshot::taskId).toList());
    }
}
