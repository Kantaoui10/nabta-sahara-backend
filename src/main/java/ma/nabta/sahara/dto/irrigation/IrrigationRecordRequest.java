
package ma.nabta.sahara.dto.irrigation;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import ma.nabta.sahara.enums.IrrigationRecordSource;

import java.math.BigDecimal;
import java.time.Instant;

public record IrrigationRecordRequest(

        @NotNull(message = "Plot ID is required") @Positive(message = "Plot ID must be positive") Long plotId,

        @NotNull(message = "Irrigation date is required") Instant irrigationDate,

        @NotNull(message = "Duration is required") @Positive(message = "Duration must be greater than zero") Integer durationMinutes,

        @NotNull(message = "Water amount is required") @DecimalMin(value = "0.01", message = "Water amount must be greater than zero") BigDecimal waterAmountLiters,

        @NotBlank(message = "Irrigation method is required") @Size(max = 50) String irrigationMethod,

        @NotNull(message = "Record source is required") IrrigationRecordSource source,

        @Size(max = 100) String recommendationId,

        String notes

) {
}
