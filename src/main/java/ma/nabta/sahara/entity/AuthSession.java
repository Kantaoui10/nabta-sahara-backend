package ma.nabta.sahara.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "auth_sessions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_auth_sessions_token_hash", columnNames = "token_hash")
}, indexes = {
        @Index(name = "idx_auth_sessions_user", columnList = "user_id"),
        @Index(name = "idx_auth_sessions_expires", columnList = "expires_at")
})
public class AuthSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // SHA-256 hex of the raw token. The raw token is never stored.
    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    public AuthSession() {
    }

    public AuthSession(String tokenHash, Long userId, Instant createdAt, Instant expiresAt) {
        this.tokenHash = tokenHash;
        this.userId = userId;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public Long getId() { return id; }

    public String getTokenHash() { return tokenHash; }

    public Long getUserId() { return userId; }

    public Instant getCreatedAt() { return createdAt; }

    public Instant getExpiresAt() { return expiresAt; }
}