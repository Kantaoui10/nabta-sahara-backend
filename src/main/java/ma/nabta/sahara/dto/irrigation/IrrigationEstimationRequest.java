package ma.nabta.sahara.dto.irrigation;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record IrrigationEstimationRequest(

        @NotBlank(message = "Crop is required") String crop,

        @NotNull(message = "Area is required") @Positive(message = "Area must be greater than zero") Double areaM2,

        @NotNull(message = "Temperature is required") Double temperatureC,

        @NotNull(message = "Humidity is required") @DecimalMin(value = "0", message = "Humidity cannot be below 0") @DecimalMax(value = "100", message = "Humidity cannot exceed 100") Double humidityPercent,

        @NotBlank(message = "Soil is required") String soil,

        @NotBlank(message = "Irrigation method is required") String irrigation,

        // ---- Optional inputs (older clients omit them and get the legacy temperature model) ----

        /** Reference evapotranspiration ET0 in mm/day (from the weather service). */
        @DecimalMin(value = "0", message = "ET0 cannot be negative") @DecimalMax(value = "20", message = "ET0 is out of range") Double et0Mm,

        /** Plot growth stage key, e.g. WHEAT_TILLERING or DATE_PALM_FLOWERING_POLLINATION. */
        @Size(max = 80) String growthStage,

        /** Total delivery rate of the irrigation system, litres per hour. */
        @Positive(message = "Flow rate must be greater than zero") Double flowRateLph,

        /** Current wind speed in km/h, used only for the timing advice. */
        @DecimalMin(value = "0", message = "Wind speed cannot be negative") Double windSpeedKmh) {
}
