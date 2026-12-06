package com.restaurant.simulation.analyzer;

import com.restaurant.common.KitchenSnapshot;
import com.restaurant.simulation.engine.DurationEstimator;
import com.restaurant.simulation.scenario.DemoKitchenSnapshots;
import com.restaurant.simulation.scenario.ScenarioCatalog;
import com.restaurant.simulation.scenario.ScenarioExample;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class DisruptionImpactEstimatorTest {
    static Stream<ScenarioExample> examples() {
        return ScenarioCatalog.examples().stream();
    }

    @ParameterizedTest
    @MethodSource("examples")
    void allSixPresentationIncidentsProduceNonnegativeDelayAndLeaveSourceIntact(ScenarioExample example) {
        var source = DemoKitchenSnapshots.presentationExample();
        var comparison = new DisruptionImpactEstimator().compare(source, example.scenario());
        assertTrue(comparison.delayMinutesByOrder().values().stream().allMatch(delay -> delay >= 0));
        assertTrue(comparison.delayMinutesByOrder().values().stream().anyMatch(delay -> delay > 0));
        assertEquals(DemoKitchenSnapshots.presentationExample(), source);
        assertSame(source, comparison.baseline().sourceSnapshot());
        assertSame(source, comparison.disrupted().sourceSnapshot());
        assertThrows(UnsupportedOperationException.class, () -> comparison.delayMinutesByOrder().clear());
    }

    @Test
    void comparesCurrentFifoWithDisruptedFifoAndRejectsDifferentSnapshots() {
        var source = DemoKitchenSnapshots.presentationExample();
        var estimator = new DurationEstimator();
        var scenario = ScenarioCatalog.presets().getFirst();
        var comparison = new DisruptionImpactEstimator().compare(source, scenario);
        assertEquals(5, comparison.delayMinutesByOrder().get("ORD-1"));
        assertEquals(0, comparison.delayMinutesByOrder().get("ORD-4"));
        assertEquals(8.6, comparison.baseline().averageWaitMinutes(), 1e-10);
        assertEquals(10.6, comparison.disrupted().averageWaitMinutes(), 1e-10);
        assertEquals(6, comparison.baseline().maxTableSpreadMinutes());
        assertEquals(11, comparison.disrupted().maxTableSpreadMinutes());
        var later = new KitchenSnapshot(source.capturedAt(), source.stations(), source.revision() + 1, source.simulatedMinute());
        assertThrows(IllegalArgumentException.class,
                () -> new DisruptionComparison(estimator.estimate(source), estimator.estimate(later, scenario)));
        assertThrows(IllegalArgumentException.class,
                () -> new DisruptionComparison(estimator.estimate(source), estimator.estimate(source)));
    }

    @Test
    void aSlowerDishDoesNotDelayTheOrderWhenAnotherStationIsStillTheBottleneck() {
        var source = DemoKitchenSnapshots.presentationExample();
        var scenario = ScenarioCatalog.presets().get(1); // Grill: 3 -> 5 min, but fryer for ORD-1 still ends at 8.
        var comparison = new DisruptionImpactEstimator().compare(source, scenario);
        var risk = new ImpactAnalyzer().analyze(source, scenario);
        assertTrue(risk.affectedOrderIds().contains("ORD-1"));
        assertEquals(8, comparison.baseline().waitTimesByOrder().get("ORD-1"));
        assertEquals(8, comparison.disrupted().waitTimesByOrder().get("ORD-1"));
        assertEquals(0, comparison.delayMinutesByOrder().get("ORD-1"));
    }
}
