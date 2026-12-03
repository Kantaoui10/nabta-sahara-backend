package ma.nabta.sahara.dto.plot;

public record PlotResponse(
                Long id,
                String name,
                String region,
                String crop,
                Double areaM2,
                Double temperatureC,
                String soil,
                String irrigation,
                String growthStage) {
}