package ma.nabta.sahara.dto.irrigation;

public record IrrigationEstimationResponse(
        long estimatedLitersPerDay,
        double baseMmPerDay,
        double efficiency,
        String recommendation,
        String disclaimer,
        // Breakdown shown on the Irrigation screen ("Calcul" card)
        double cropNeedMm,
        double soilFactor,
        double temperatureFactor,
        double humidityFactor,
        double areaM2,
        // ---- Phase 2 ----
        /** ET0_KC (FAO-56: ET0 × Kc) or TEMPERATURE_MODEL (legacy fallback). */
        String method,
        /** Reference evapotranspiration used (mm/day); null with the legacy model. */
        Double et0Mm,
        /** Crop coefficient used; null with the legacy model. */
        Double kc,
        /** True when the growth stage was unknown and a mid-season Kc was assumed. */
        boolean kcAssumed,
        /** Irrigation run time in minutes, only when a flow rate was provided. */
        Long durationMinutes,
        /** i18n key with the suggested irrigation window. */
        String bestTimeKey) {
}
