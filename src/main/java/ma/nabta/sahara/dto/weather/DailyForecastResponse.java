
package ma.nabta.sahara.dto.weather;

public record DailyForecastResponse(
        String dayKey,
        String conditionKey,
        String icon,
        double maxTemperatureC,
        double minTemperatureC,
        int rainProbability) {
}
