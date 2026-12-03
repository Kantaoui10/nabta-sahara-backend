
package ma.nabta.sahara.dto.recommendation;

import java.math.BigDecimal;
import java.time.Instant;

public record RecommendationResponse(

        Long id,
        Long plotId,
        String plotName,
        String region,
        String cityId,
        String cityNameKey,
        String crop,
        String growthStage,
        String type,
        String priority,
        String status,
        String titleKey,
        String descriptionKey,
        String actionKey,
        BigDecimal temperatureC,
        BigDecimal humidityPercent,
        BigDecimal windSpeedKmh,
        BigDecimal rainProbability,
        BigDecimal evaporationMm,
        Instant createdAt,
        Instant updatedAt

) {
}
