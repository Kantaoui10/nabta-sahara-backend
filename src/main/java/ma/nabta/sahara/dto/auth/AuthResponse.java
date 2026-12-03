package ma.nabta.sahara.dto.auth;

public record AuthResponse(
    Long id,
    String fullName,
    String email,
    String farmName,
    String role,
    String token
) {}
