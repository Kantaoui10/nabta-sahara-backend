
package ma.nabta.sahara.dto.irrigation;

public record IrrigationEstimationResponse(
        long estimatedLitersPerDay,
        double baseMmPerDay,
        double efficiency,
        String recommendation,
        String disclaimer) {
}
