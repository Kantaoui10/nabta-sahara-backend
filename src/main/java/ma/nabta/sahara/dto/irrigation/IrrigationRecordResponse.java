
package ma.nabta.sahara.dto.irrigation;

import ma.nabta.sahara.enums.IrrigationRecordSource;

import java.math.BigDecimal;
import java.time.Instant;

public record IrrigationRecordResponse(

        Long id,
        Long plotId,
        String plotName,
        Instant irrigationDate,
        Integer durationMinutes,
        BigDecimal waterAmountLiters,
        String irrigationMethod,
        IrrigationRecordSource source,
        String recommendationId,
        String notes,
        Instant createdAt

) {
}
