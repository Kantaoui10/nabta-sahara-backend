
package ma.nabta.sahara.dto.recommendation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record RecommendationStatusRequest(

        @NotBlank @Pattern(regexp = "PENDING|APPLIED|DISMISSED") String status

) {
}
