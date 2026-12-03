
package ma.nabta.sahara.dto.recommendation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record RecommendationRequest(

        @NotNull Long plotId,

        @NotBlank String deduplicationKey,

        @NotBlank String type,

        @NotBlank String priority,

        @NotBlank String titleKey,

        @NotBlank String descriptionKey,

        @NotBlank String actionKey,

        String cityId,

        String cityNameKey,

        String crop,

        String growthStage,

        BigDecimal temperatureC,

        @PositiveOrZero BigDecimal humidityPercent,

        @PositiveOrZero BigDecimal windSpeedKmh,

        @PositiveOrZero BigDecimal rainProbability,

        @PositiveOrZero BigDecimal evaporationMm

) {
}
