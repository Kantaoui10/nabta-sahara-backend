package ma.nabta.sahara.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class WaterQuotaServiceTest {

    @Test
    void noAlertBelowEightyFivePercent() {
        assertNull(WaterQuotaService.alertLevel(84_000, 100));
    }

    @Test
    void warnsFromEightyFivePercent() {
        assertEquals("WARN", WaterQuotaService.alertLevel(85_000, 100));
        assertEquals("WARN", WaterQuotaService.alertLevel(99_999, 100));
    }

    @Test
    void overWhenAllowanceReached() {
        assertEquals("OVER", WaterQuotaService.alertLevel(100_000, 100));
        assertEquals("OVER", WaterQuotaService.alertLevel(150_000, 100));
    }

    @Test
    void noAlertWithoutAllowance() {
        assertNull(WaterQuotaService.alertLevel(10_000, 0));
    }
}
