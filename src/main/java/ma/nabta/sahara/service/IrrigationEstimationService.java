package ma.nabta.sahara.service;

import ma.nabta.sahara.dto.irrigation.IrrigationEstimationRequest;
import ma.nabta.sahara.dto.irrigation.IrrigationEstimationResponse;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;

/**
 * Daily irrigation estimate.
 *
 * <p>Preferred method (when ET0 is available and the crop is known): FAO-56 crop evapotranspiration,
 * {@code ETc = ET0 × Kc}, divided by the irrigation-system efficiency. Otherwise the previous
 * temperature/humidity model is used so older clients keep working.
 *
 * <p>The Kc values below are generic reference values (FAO-56, table 12) interpolated by growth stage.
 * They are NOT a substitute for local agronomic advice and should be reviewed by an agronomist before
 * the application is relied on in the field.
 */
@Service
public class IrrigationEstimationService {

    public static final String METHOD_ET0_KC = "ET0_KC";
    public static final String METHOD_TEMPERATURE = "TEMPERATURE_MODEL";

    private static final double DEFAULT_CROP_NEED_MM = 4.5;
    private static final double DEFAULT_SOIL_FACTOR = 1.0;
    private static final double DEFAULT_EFFICIENCY = 0.7;

    private static final double HOT_TEMPERATURE_C = 30.0;
    private static final double WINDY_KMH = 20.0;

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

    private enum Crop { WHEAT, DATES, TOMATO, UNKNOWN }

    // Kc by growth-stage suffix (the part after WHEAT_ / TOMATO_ / DATE_PALM_).
    private static final Map<String, Double> WHEAT_KC = Map.of(
            "GERMINATION", 0.40,
            "TILLERING", 0.65,
            "STEM_ELONGATION", 0.95,
            "HEADING_FLOWERING", 1.15,
            "GRAIN_FILLING", 0.85,
            "MATURITY", 0.35);

    private static final Map<String, Double> TOMATO_KC = Map.of(
            "SEEDLING", 0.60,
            "VEGETATIVE_GROWTH", 0.85,
            "FLOWERING", 1.15,
            "FRUIT_SET", 1.15,
            "FRUIT_RIPENING", 0.85);

    private static final Map<String, Double> DATES_KC = Map.of(
            "ESTABLISHMENT", 0.70,
            "VEGETATIVE_GROWTH", 0.90,
            "FLOWERING_POLLINATION", 0.95,
            "FRUIT_DEVELOPMENT", 0.95,
            "FRUIT_RIPENING", 0.90);

    private static final double WHEAT_KC_DEFAULT = 0.95;
    private static final double TOMATO_KC_DEFAULT = 1.00;
    private static final double DATES_KC_DEFAULT = 0.95;

    public IrrigationEstimationResponse estimate(
            IrrigationEstimationRequest request) {

        Crop crop = classifyCrop(request.crop());
        double soilFactor = SOIL_FACTORS.getOrDefault(
                normalize(request.soil()), DEFAULT_SOIL_FACTOR);
        String irrigationKey = normalize(request.irrigation());
        double efficiency = IRRIGATION_EFFICIENCIES.getOrDefault(
                irrigationKey, DEFAULT_EFFICIENCY);

        Double et0 = request.et0Mm();
        boolean useEt0 = et0 != null && et0 > 0 && crop != Crop.UNKNOWN;

        double baseMmPerDay;
        double cropNeedMm;
        double temperatureFactor;
        double humidityFactor;
        double appliedSoilFactor;
        Double kc = null;
        boolean kcAssumed = false;
        String method;

        if (useEt0) {
            KcResult result = resolveKc(crop, request.growthStage());
            kc = result.kc();
            kcAssumed = result.assumed();
            baseMmPerDay = et0 * kc;
            cropNeedMm = baseMmPerDay;
            // ETc already reflects temperature, humidity and wind through ET0.
            temperatureFactor = 1.0;
            humidityFactor = 1.0;
            appliedSoilFactor = 1.0;
            method = METHOD_ET0_KC;
        } else {
            cropNeedMm = resolveCropNeed(request.crop());
            temperatureFactor = Math.max(
                    0.8,
                    Math.min(
                            1.4,
                            1 + (request.temperatureC() - 25) * 0.02));
            humidityFactor = Math.max(
                    0.75,
                    Math.min(
                            1.15,
                            1.1 - request.humidityPercent() * 0.005));
            appliedSoilFactor = soilFactor;
            baseMmPerDay = cropNeedMm * appliedSoilFactor * temperatureFactor * humidityFactor;
            method = METHOD_TEMPERATURE;
        }

        // 1 mm of water over 1 m² = 1 litre; divide by efficiency to get what must be applied.
        double estimatedLiters = (request.areaM2() * baseMmPerDay) / efficiency;

        String recommendation = "IRRIGATION_PAGE.RESULT.NORMAL";
        if (baseMmPerDay >= 6) {
            recommendation = "IRRIGATION_PAGE.RESULT.HIGH";
        } else if (baseMmPerDay <= 3) {
            recommendation = "IRRIGATION_PAGE.RESULT.LOW";
        }

        long roundedLiters = Math.round(estimatedLiters);

        Long durationMinutes = null;
        Double flow = request.flowRateLph();
        if (flow != null && flow > 0) {
            durationMinutes = Math.max(1L, Math.round(estimatedLiters / flow * 60.0));
        }

        return new IrrigationEstimationResponse(
                roundedLiters,
                round2(baseMmPerDay),
                efficiency,
                recommendation,
                "IRRIGATION_PAGE.RESULT.DISCLAIMER",
                round2(cropNeedMm),
                appliedSoilFactor,
                round2(temperatureFactor),
                round2(humidityFactor),
                request.areaM2(),
                method,
                useEt0 ? round2(et0) : null,
                kc,
                kcAssumed,
                durationMinutes,
                bestTimeKey(request.temperatureC(), request.windSpeedKmh(), irrigationKey));
    }

    /** Generic horticultural timing advice; it does not replace local knowledge. */
    private static String bestTimeKey(Double temperatureC, Double windKmh, String irrigationKey) {
        boolean sprinkler = irrigationKey.contains("sprinkler");
        if (sprinkler && windKmh != null && windKmh >= WINDY_KMH) {
            return "IRRIGATION_PAGE.BEST_TIME.CALM";
        }
        if (temperatureC != null && temperatureC >= HOT_TEMPERATURE_C) {
            return "IRRIGATION_PAGE.BEST_TIME.EARLY";
        }
        return "IRRIGATION_PAGE.BEST_TIME.MORNING_OR_EVENING";
    }

    private record KcResult(double kc, boolean assumed) {
    }

    private static KcResult resolveKc(Crop crop, String growthStage) {
        Map<String, Double> table;
        double fallback;
        String prefix;
        switch (crop) {
            case WHEAT -> {
                table = WHEAT_KC;
                fallback = WHEAT_KC_DEFAULT;
                prefix = "WHEAT_";
            }
            case TOMATO -> {
                table = TOMATO_KC;
                fallback = TOMATO_KC_DEFAULT;
                prefix = "TOMATO_";
            }
            default -> {
                table = DATES_KC;
                fallback = DATES_KC_DEFAULT;
                prefix = "DATE_PALM_";
            }
        }

        String stage = growthStage == null ? "" : growthStage.trim().toUpperCase(Locale.ROOT);
        if (stage.startsWith(prefix)) {
            Double value = table.get(stage.substring(prefix.length()));
            if (value != null) {
                return new KcResult(value, false);
            }
        }
        return new KcResult(fallback, true);
    }

    private static Crop classifyCrop(String crop) {
        String n = normalize(crop);

        if (n.contains("wheat") || n.contains("triticum") || n.contains("قمح") || n.equals("ble")) {
            return Crop.WHEAT;
        }
        if (n.contains("date") || n.contains("palm") || n.contains("dattier") || n.contains("datte")
                || n.contains("نخيل") || n.contains("تمر")) {
            return Crop.DATES;
        }
        if (n.contains("tomat") || n.contains("طماطم") || n.contains("طماطة")) {
            return Crop.TOMATO;
        }
        return Crop.UNKNOWN;
    }

    private static double round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    /** Legacy flat daily need (mm/day) per crop, used when ET0 is not available. */
    private static double resolveCropNeed(String crop) {
        return switch (classifyCrop(crop)) {
            case WHEAT -> 4.0;
            case DATES -> 5.0;
            case TOMATO -> 5.5;
            case UNKNOWN -> DEFAULT_CROP_NEED_MM;
        };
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
