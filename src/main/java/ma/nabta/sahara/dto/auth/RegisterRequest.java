package ma.nabta.sahara.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank @Size(min = 2, max = 150) String fullName,
    @NotBlank @Email String email,
    @NotBlank @Size(min = 6, max = 120) String password,
    String farmName
) {}
