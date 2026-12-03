
package ma.nabta.sahara.dto.weather;

import java.util.List;

public record WeatherResponse(
        String cityId,
        double temperatureC,
        int humidityPercent,
        double windSpeedKmh,
        int rainProbability,
        double evaporationMm,
        String conditionKey,
        String alertType,
        String alertMessageKey,
        List<DailyForecastResponse> forecast) {
}
