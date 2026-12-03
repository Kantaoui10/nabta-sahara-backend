
package ma.nabta.sahara.service;

import ma.nabta.sahara.dto.irrigation.IrrigationEstimationRequest;
import ma.nabta.sahara.dto.irrigation.IrrigationEstimationResponse;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

@Service
public class IrrigationEstimationService {

    private static final Map<String, Double> CROP_NEEDS = Map.of(
            "Wheat", 4.0,
            "Dates", 5.0,
            "Tomato", 5.5);

    private static final Map<String, Double> SOIL_FACTORS = Map.of(
            "Sandy", 1.1,
            "Clay", 0.95,
            "Loamy", 1.0,
            "Sandy Loam", 1.05);

    private static final Map<String, Double> IRRIGATION_EFFICIENCIES = Map.of(
            "Drip", 0.9,
            "Sprinkler", 0.75,
            "Surface", 0.6);

    public IrrigationEstimationResponse estimate(
            IrrigationEstimationRequest request) {

        // 1. Crop factor
        double cropBase = CROP_NEEDS.getOrDefault(
                request.crop(), 4.5);

        // 2. Soil factor
        double soilFactor = SOIL_FACTORS.getOrDefault(
                request.soil(), 1.0);

        // 3. Irrigation efficiency
        double efficiency = IRRIGATION_EFFICIENCIES.getOrDefault(
                request.irrigation(), 0.7);

        // 4. Temperature factor
        double temperatureFactor = Math.max(
                0.8,
                Math.min(
                        1.4,
                        1 + (request.temperatureC() - 25) * 0.02));

        // 5. Humidity factor
        double humidityFactor = Math.max(
                0.75,
                Math.min(
                        1.15,
                        1.1 - request.humidityPercent() * 0.005));

        // 6. Daily base water requirement in mm
        double baseMmPerDay = cropBase * soilFactor * temperatureFactor * humidityFactor;

        // 7. Estimated daily water volume in liters
        // 1 mm of water over 1 m² = 1 liter
        double estimatedLiters = (request.areaM2() * baseMmPerDay) / efficiency;

        // 8. Recommendation
        String recommendation = "IRRIGATION_PAGE.RESULT.NORMAL";

        if (baseMmPerDay >= 6) {
            recommendation = "IRRIGATION_PAGE.RESULT.HIGH";
        } else if (baseMmPerDay <= 3) {
            recommendation = "IRRIGATION_PAGE.RESULT.LOW";
        }

        // 9. Round results
        long roundedLiters = Math.round(estimatedLiters);

        double roundedBaseMm = BigDecimal.valueOf(baseMmPerDay)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();

        return new IrrigationEstimationResponse(
                roundedLiters,
                roundedBaseMm,
                efficiency,
                recommendation,
                "IRRIGATION_PAGE.RESULT.DEMO_DISCLAIMER");
    }
}
