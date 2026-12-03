package ma.nabta.sahara.dto.recommendation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Size limits mirror the column lengths in the Recommendation entity,
 * so invalid input is rejected with 400 instead of failing in the database.
 */
public record RecommendationRequest(

        @NotNull @Positive Long plotId,

        @NotBlank @Size(max = 180) String deduplicationKey,

        @NotBlank @Pattern(regexp = "HEAT|WIND|RAIN|CROP") String type,

        @NotBlank @Pattern(regexp = "HIGH|MEDIUM|LOW") String priority,

        @NotBlank @Size(max = 255) String titleKey,

        @NotBlank @Size(max = 255) String descriptionKey,

        @NotBlank @Size(max = 255) String actionKey,

        @Size(max = 100) String cityId,

        @Size(max = 150) String cityNameKey,

        @Size(max = 100) String crop,

        @Size(max = 80) String growthStage,

        BigDecimal temperatureC,

        @PositiveOrZero BigDecimal humidityPercent,

        @PositiveOrZero BigDecimal windSpeedKmh,

        @PositiveOrZero BigDecimal rainProbability,

        @PositiveOrZero BigDecimal evaporationMm

) {
}