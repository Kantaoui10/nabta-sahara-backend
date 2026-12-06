package ma.nabta.sahara.dto.water;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record WaterQuotaRequest(
        @NotBlank String sourceType,
        @NotNull @Positive Double monthlyQuotaM3) {
}
