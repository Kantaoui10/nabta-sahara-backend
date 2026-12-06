package ma.nabta.sahara.dto.water;

/**
 * @param usedLitersThisMonth recorded irrigation (irrigation log) on plots that use this source, since the 1st of the month
 * @param plotsCount          number of the user's plots that use this source
 */
public record WaterQuotaResponse(
        String sourceType,
        double monthlyQuotaM3,
        double usedLitersThisMonth,
        int plotsCount,
        int daysInMonth,
        int dayOfMonth) {
}
