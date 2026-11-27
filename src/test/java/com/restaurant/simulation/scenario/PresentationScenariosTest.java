package com.restaurant.simulation.scenario;

import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.simulation.analyzer.ImpactAnalyzer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class PresentationScenariosTest {
    static Stream<ScenarioExample> examples() {
        return ScenarioCatalog.examples().stream();
    }

    @ParameterizedTest(name = "scenario {index} has direct, related and unrelated work")
    @MethodSource("examples")
    void everyPresetProducesMeaningfulAndIsolatedImpact(ScenarioExample example) {
        var snapshot = DemoKitchenSnapshots.presentationExample();
        var original = DemoKitchenSnapshots.presentationExample();
        var report = new ImpactAnalyzer().analyze(snapshot, example.scenario());
        assertTrue(report.hasImpact());
        assertFalse(report.relatedTasks().isEmpty());
        assertFalse(report.unaffectedTasks().isEmpty());
        assertTrue(report.directlyAffectedTasks().stream()
                .allMatch(task -> task.stationType() == example.scenario().targetStation()));
        assertTrue(report.relatedTasks().stream()
                .noneMatch(task -> task.stationType() == example.scenario().targetStation()));
        var ids = Stream.of(report.directlyAffectedTasks(), report.relatedTasks(), report.unaffectedTasks())
                .flatMap(java.util.Collection::stream).map(KitchenTaskSnapshot::taskId).toList();
        assertEquals(10, ids.size());
        assertEquals(10, ids.stream().distinct().count());
        assertEquals(original, snapshot);
    }
}
