package com.restaurant.simulation.scenario;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.StationType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class ScenarioCatalogTest {
    @Test
    void createsImmutablePresetsAndNormalizesCustomInput() {
        var presets = ScenarioCatalog.presets();
        assertEquals(5, presets.getFirst().outageMinutes());
        assertEquals(StationType.FRYER, presets.getFirst().targetStation());
        assertThrows(UnsupportedOperationException.class, presets::clear);
        var custom = ScenarioCatalog.create(" CUSTOM ", " Test ", StationType.OVEN, 0, 1.0, null);
        assertEquals("CUSTOM", custom.scenarioId());
        assertEquals("Test", custom.name());
        assertEquals("", custom.description());
    }

    @ParameterizedTest
    @ValueSource(doubles = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 0.5, 0, -1})
    void rejectsInvalidMultipliers(double multiplier) {
        assertThrows(IllegalArgumentException.class, () -> ScenarioCatalog.create(
                "INVALID", "Test", StationType.FRYER, 5, multiplier, ""));
    }

    @Test
    void rejectsInvalidOutageAndRequiredFields() {
        assertThrows(IllegalArgumentException.class, () -> ScenarioCatalog.create(
                "X", "Test", StationType.FRYER, -1, 1, ""));
        assertThrows(IllegalArgumentException.class, () -> ScenarioCatalog.create(
                " ", "Test", StationType.FRYER, 1, 1, ""));
        assertThrows(IllegalArgumentException.class, () -> ScenarioCatalog.create(
                "X", " ", StationType.FRYER, 1, 1, ""));
        assertThrows(NullPointerException.class, () -> ScenarioCatalog.create(
                "X", "Test", null, 1, 1, ""));
    }

    @Test
    void protectsBoundaryAgainstInvalidScenariosBuiltOutsideCatalog() {
        var invalid = new DisruptionScenario("X", "Test", StationType.FRYER, 5, Double.NaN, "");
        assertThrows(IllegalArgumentException.class, () -> ScenarioCatalog.validate(invalid));
    }
}
