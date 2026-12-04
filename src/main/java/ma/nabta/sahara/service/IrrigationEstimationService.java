package ma.nabta.sahara.service;

import ma.nabta.sahara.dto.irrigation.IrrigationEstimationRequest;
import ma.nabta.sahara.dto.irrigation.IrrigationEstimationResponse;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;

@Service
public class IrrigationEstimationService {

    private static final double DEFAULT_CROP_NEED_MM = 4.5;
    private static final double DEFAULT_SOIL_FACTOR = 1.0;
    private static final double DEFAULT_EFFICIENCY = 0.7;

    // Keys are normalized: lowercase, no accents, no spaces/punctuation.
    private static final Map<String, Double> SOIL_FACTORS = Map.of(
            "sandy", 1.1,
            "clay", 0.95,
            "loamy", 1.0,
            "sandyloam", 1.05);

    private static final Map<String, Double> IRRIGATION_EFFICIENCIES = Map.of(
            "drip", 0.9,
            "sprinkler", 0.75,
            "surface", 0.6,
            "flood", 0.6);

    public IrrigationEstimationResponse estimate(
            IrrigationEstimationRequest request) {

        // 1. Crop factor (accepts "Dates", "dates", "Date Palm", "DATE_PALM", "نخيل", ...)
        double cropBase = resolveCropNeed(request.crop());

        // 2. Soil factor
        double soilFactor = SOIL_FACTORS.getOrDefault(
                normalize(request.soil()), DEFAULT_SOIL_FACTOR);

        // 3. Irrigation efficiency
        double efficiency = IRRIGATION_EFFICIENCIES.getOrDefault(
                normalize(request.irrigation()), DEFAULT_EFFICIENCY);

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

    /**
     * Mirrors the frontend utils/crop.ts classification.
     */
    private static double resolveCropNeed(String crop) {
        String n = normalize(crop);

        if (n.contains("wheat") || n.contains("triticum") || n.contains("قمح") || n.equals("ble")) {
            return 4.0;
        }

        if (n.contains("date") || n.contains("palm") || n.contains("dattier") || n.contains("datte")
                || n.contains("نخيل") || n.contains("تمر")) {
            return 5.0;
        }

        if (n.contains("tomat") || n.contains("طماطم") || n.contains("طماطة")) {
            return 5.5;
        }

        return DEFAULT_CROP_NEED_MM;
    }

    /**
     * Lowercase, strip accents/diacritics, and drop spaces, underscores and punctuation.
     */
    private static String normalize(String value) {
        if (value == null) {
            return "";
        }

        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^\\p{L}\\p{N}]", "");
    }
}