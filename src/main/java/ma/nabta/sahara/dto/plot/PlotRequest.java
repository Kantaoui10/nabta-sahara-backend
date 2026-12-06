package ma.nabta.sahara.dto.plot;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PlotRequest(

                @NotBlank(message = "Plot name is required") @Size(max = 150, message = "Plot name must not exceed 150 characters") String name,

                @NotBlank(message = "Region is required") @Size(max = 100, message = "Region must not exceed 100 characters") String region,

                @NotBlank(message = "Crop is required") @Size(max = 50) String crop,

                @NotNull(message = "Area is required") @Positive(message = "Area must be greater than zero") Double areaM2,

                @NotNull(message = "Temperature is required") Double temperatureC,

                @NotBlank(message = "Soil type is required") @Size(max = 50) String soil,

                @NotBlank(message = "Irrigation type is required") @Size(max = 50) String irrigation,

                @NotBlank(message = "Growth stage is required") @Size(max = 80) String growthStage,

                // Optional fields (older clients may omit them)
                LocalDate plantingDate,

                @Size(max = 30) String waterSource,

                @Positive(message = "Flow rate must be greater than zero") Double flowRateLph,

                @Size(max = 20000) String boundary

) {
}