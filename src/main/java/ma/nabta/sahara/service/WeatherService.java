package ma.nabta.sahara.service;

import ma.nabta.sahara.dto.weather.DailyForecastResponse;
import ma.nabta.sahara.dto.weather.WeatherResponse;

import tools.jackson.databind.JsonNode;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fetches live weather data from Open-Meteo and caches each city for 10 minutes.
 * When the provider is unreachable, the last known data is returned so that
 * the application does not fail in a poor-connectivity environment.
 *
 * Wind-alert threshold unified with the recommendation service: 30 km/h.
 */
@Service
public class WeatherService {

    private static final Duration CACHE_TTL = Duration.ofMinutes(10);

    private record CachedWeather(WeatherResponse data, Instant fetchedAt) {
        boolean isStale() {
            return Instant.now().isAfter(fetchedAt.plus(CACHE_TTL));
        }
    }

    private final RestClient restClient;

    private final Map<String, CachedWeather> cache = new ConcurrentHashMap<>();

    private static final Map<String, CityCoordinates> CITIES = Map.of(
            "smara", new CityCoordinates(26.7384, -11.6710),
            "laayoune", new CityCoordinates(27.1536, -13.2033),
            "guelmim", new CityCoordinates(28.9870, -10.0570),
            "tantan", new CityCoordinates(28.4370, -11.1030),
            "dakhla", new CityCoordinates(23.6848, -15.9570),
            "boujdour", new CityCoordinates(26.1267, -14.4847),
            "tarfaya", new CityCoordinates(27.9392, -12.9261));

    public WeatherService() {
        this.restClient = RestClient.builder()
                .baseUrl("https://api.open-meteo.com")
                .build();
    }

    public WeatherResponse getWeather(String cityId) {

        String normalizedCityId = cityId == null
                ? ""
                : cityId.trim().toLowerCase();

        CityCoordinates coordinates = CITIES.get(normalizedCityId);

        if (coordinates == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported city: " + cityId);
        }

        // Return cached value while still fresh.
        CachedWeather existing = cache.get(normalizedCityId);
        if (existing != null && !existing.isStale()) {
            return existing.data();
        }

        try {
            WeatherResponse fresh = fetchFromProvider(normalizedCityId, coordinates);
            cache.put(normalizedCityId, new CachedWeather(fresh, Instant.now()));
            return fresh;

        } catch (Exception exception) {
            // Provider is unreachable: return stale data if available,
            // otherwise propagate the error.
            if (existing != null) {
                System.out.println(
                        "[WeatherService] Provider unavailable, serving stale cache for " +
                        normalizedCityId + " (age: " +
                        Duration.between(existing.fetchedAt(), Instant.now()).toMinutes() + " min)");
                return existing.data();
            }

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Weather provider is unavailable",
                    exception);
        }
    }

    private WeatherResponse fetchFromProvider(
            String normalizedCityId,
            CityCoordinates coordinates) {

        JsonNode response;

        try {
            response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/v1/forecast")
                            .queryParam("latitude", coordinates.latitude())
                            .queryParam("longitude", coordinates.longitude())
                            .queryParam(
                                    "current",
                                    "temperature_2m,relative_humidity_2m," +
                                            "wind_speed_10m,weather_code")
                            .queryParam(
                                    "daily",
                                    "weather_code,temperature_2m_max," +
                                            "temperature_2m_min," +
                                            "precipitation_probability_max," +
                                            "et0_fao_evapotranspiration")
                            .queryParam("forecast_days", 5)
                            .queryParam("timezone", "Africa/Casablanca")
                            .build())
                    .retrieve()
                    .body(JsonNode.class);

        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Weather provider is unavailable",
                    exception);
        }

        if (response == null || response.path("current").isMissingNode()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Invalid response from weather provider");
        }

        JsonNode current = response.path("current");
        JsonNode daily = response.path("daily");

        double temperature = current.path("temperature_2m").asDouble();
        int humidity = current.path("relative_humidity_2m").asInt();
        double windSpeed = current.path("wind_speed_10m").asDouble();
        int weatherCode = current.path("weather_code").asInt();

        int rainProbability = daily
                .path("precipitation_probability_max").path(0).asInt(0);

        double evaporation = daily
                .path("et0_fao_evapotranspiration").path(0).asDouble(0.0);

        List<DailyForecastResponse> forecast = buildForecast(daily);

        String condition = getConditionKey(weatherCode);

        // Alert thresholds unified with the recommendation service:
        // heat >= 38 °C (general alert), wind >= 30 km/h.
        String alertType = getAlertType(temperature, windSpeed);

        return new WeatherResponse(
                normalizedCityId,
                temperature,
                humidity,
                windSpeed,
                rainProbability,
                evaporation,
                condition,
                alertType,
                "WEATHER_PAGE.ALERTS." + alertType,
                forecast);
    }

    private List<DailyForecastResponse> buildForecast(JsonNode daily) {

        List<DailyForecastResponse> forecast = new ArrayList<>();

        JsonNode dates = daily.path("time");
        JsonNode codes = daily.path("weather_code");
        JsonNode maxTemperatures = daily.path("temperature_2m_max");
        JsonNode minTemperatures = daily.path("temperature_2m_min");
        JsonNode rainProbabilities = daily.path("precipitation_probability_max");

        int count = Math.min(5, dates.size());

        for (int index = 0; index < count; index++) {

            int code = codes.path(index).asInt();

            forecast.add(
                    new DailyForecastResponse(
                            "WEATHER_PAGE.DAYS.DAY_" + (index + 1),
                            getConditionKey(code),
                            getWeatherIcon(code),
                            maxTemperatures.path(index).asDouble(),
                            minTemperatures.path(index).asDouble(),
                            rainProbabilities.path(index).asInt(0)));
        }

        return forecast;
    }

    private String getConditionKey(int weatherCode) {

        if (weatherCode == 0) {
            return "WEATHER_PAGE.CONDITIONS.SUNNY";
        }

        if (weatherCode == 1 || weatherCode == 2) {
            return "WEATHER_PAGE.CONDITIONS.PARTLY_CLOUDY";
        }

        if (weatherCode == 3 ||
                weatherCode == 45 ||
                weatherCode == 48) {
            return "WEATHER_PAGE.CONDITIONS.CLOUDY";
        }

        if (weatherCode >= 51 && weatherCode <= 82) {
            return "WEATHER_PAGE.CONDITIONS.RAINY";
        }

        if (weatherCode >= 95) {
            return "WEATHER_PAGE.CONDITIONS.RAINY";
        }

        return "WEATHER_PAGE.CONDITIONS.CLOUDY";
    }

    private String getWeatherIcon(int weatherCode) {

        if (weatherCode == 0) {
            return "sun";
        }

        if (weatherCode == 1 || weatherCode == 2) {
            return "cloud-sun";
        }

        if (weatherCode == 3 ||
                weatherCode == 45 ||
                weatherCode == 48) {
            return "cloud";
        }

        if (weatherCode >= 51) {
            return "cloud-rain";
        }

        return "cloud";
    }

    private String getAlertType(double temperature, double windSpeed) {

        if (temperature >= 38) {
            return "HEAT";
        }

        // Unified with RecommendationsService.WIND_THRESHOLD = 30 km/h.
        if (windSpeed >= 30) {
            return "WIND";
        }

        return "NORMAL";
    }

    private record CityCoordinates(
            double latitude,
            double longitude) {
    }
}