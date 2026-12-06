package ma.nabta.sahara.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ma.nabta.sahara.dto.irrigation.IrrigationEstimationRequest;
import ma.nabta.sahara.dto.irrigation.IrrigationEstimationResponse;

import org.junit.jupiter.api.Test;

class IrrigationEstimationServiceTest {

    private final IrrigationEstimationService service = new IrrigationEstimationService();

    @Test
    void usesEt0TimesKcWhenEt0AndKnownCrop() {
        IrrigationEstimationResponse r = service.estimate(new IrrigationEstimationRequest(
                "Dates", 20000.0, 34.0, 18.0, "Sandy", "Drip",
                4.77, "DATE_PALM_FLOWERING_POLLINATION", 20000.0, 12.0));

        assertEquals(IrrigationEstimationService.METHOD_ET0_KC, r.method());
        assertEquals(0.95, r.kc());
        assertFalse(r.kcAssumed());
        assertEquals(4.77, r.et0Mm());
        // 20 000 m² × (4.77 × 0.95) mm ÷ 0.9 efficiency ≈ 100 700 L/day
        assertEquals(100_700L, r.estimatedLitersPerDay());
        // 100 700 L at 20 000 L/h ≈ 302 minutes
        assertEquals(302L, r.durationMinutes());
    }

    @Test
    void fallsBackToTemperatureModelWithoutEt0() {
        IrrigationEstimationResponse r = service.estimate(new IrrigationEstimationRequest(
                "Wheat", 5000.0, 34.0, 18.0, "Sandy", "Sprinkler",
                null, null, null, 30.0));

        assertEquals(IrrigationEstimationService.METHOD_TEMPERATURE, r.method());
        assertNull(r.et0Mm());
        assertNull(r.kc());
        assertNull(r.durationMinutes());
        // Windy sprinkler irrigation: advise waiting for calm hours.
        assertEquals("IRRIGATION_PAGE.BEST_TIME.CALM", r.bestTimeKey());
    }

    @Test
    void unknownStageAssumesMidSeasonKc() {
        IrrigationEstimationResponse r = service.estimate(new IrrigationEstimationRequest(
                "Tomato", 300.0, 20.0, 50.0, "Sandy", "Drip",
                5.0, "UNSPECIFIED", null, null));

        assertTrue(r.kcAssumed());
        assertEquals(1.0, r.kc());
    }

    @Test
    void unknownCropKeepsLegacyModelEvenWithEt0() {
        IrrigationEstimationResponse r = service.estimate(new IrrigationEstimationRequest(
                "Luzerne", 1000.0, 34.0, 18.0, "Sandy", "Drip",
                5.0, null, null, 5.0));

        assertEquals(IrrigationEstimationService.METHOD_TEMPERATURE, r.method());
        assertEquals("IRRIGATION_PAGE.BEST_TIME.EARLY", r.bestTimeKey());
    }
}
