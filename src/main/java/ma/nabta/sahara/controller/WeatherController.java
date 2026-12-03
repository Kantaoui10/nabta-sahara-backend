
package ma.nabta.sahara.controller;

import ma.nabta.sahara.dto.weather.WeatherResponse;
import ma.nabta.sahara.service.WeatherService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/weather")
public class WeatherController {

    private final WeatherService weatherService;

    public WeatherController(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    // GET /api/weather?city=smara
    @GetMapping
    public ResponseEntity<WeatherResponse> getWeather(
            @RequestParam(defaultValue = "smara") String city) {
        return ResponseEntity.ok(
                weatherService.getWeather(city));
    }
}
