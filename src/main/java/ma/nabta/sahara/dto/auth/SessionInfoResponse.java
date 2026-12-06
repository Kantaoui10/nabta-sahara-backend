package ma.nabta.sahara.dto.auth;

import java.time.Instant;

public record SessionInfoResponse(
    Long id,
    Instant createdAt,
    Instant expiresAt,
    boolean current
) {}
