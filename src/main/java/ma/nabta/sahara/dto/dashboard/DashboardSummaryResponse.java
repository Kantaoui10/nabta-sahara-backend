
package ma.nabta.sahara.dto.dashboard;

import ma.nabta.sahara.dto.irrigation.IrrigationRecordResponse;

import java.math.BigDecimal;

public record DashboardSummaryResponse(
        long totalPlots,
        long totalIrrigationRecords,
        BigDecimal totalWaterConsumedLiters,
        long irrigatedPlotsCount,
        IrrigationRecordResponse lastIrrigation) {
}
