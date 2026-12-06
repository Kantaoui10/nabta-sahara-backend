package ma.nabta.sahara.dto.plot;

import java.time.LocalDate;

public record PlotResponse(
                Long id,
                String name,
                String region,
                String crop,
                Double areaM2,
                Double temperatureC,
                String soil,
                String irrigation,
                String growthStage,
                LocalDate plantingDate,
                String waterSource,
                Double flowRateLph,
                String boundary) {
}