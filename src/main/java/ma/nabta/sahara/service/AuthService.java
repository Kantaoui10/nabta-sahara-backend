package ma.nabta.sahara.service;

import ma.nabta.sahara.dto.auth.AuthResponse;
import ma.nabta.sahara.dto.auth.LoginRequest;
import ma.nabta.sahara.dto.auth.RegisterRequest;
import ma.nabta.sahara.dto.auth.ResetPasswordRequest;
import ma.nabta.sahara.dto.auth.SessionInfoResponse;
import ma.nabta.sahara.dto.auth.UpdateProfileRequest;
import ma.nabta.sahara.entity.AuthSession;
import ma.nabta.sahara.entity.PasswordResetToken;
import ma.nabta.sahara.entity.Plot;
import ma.nabta.sahara.entity.User;
import ma.nabta.sahara.repository.AuthSessionRepository;
import ma.nabta.sahara.repository.PasswordResetTokenRepository;
import ma.nabta.sahara.repository.PlotRepository;
import ma.nabta.sahara.repository.UserRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/**
 * Authentication service.
 * Sessions and password-reset tokens are stored in the database as SHA-256 hashes,
 * so they survive restarts, expire, and a database leak does not expose usable tokens.
 *
 * noRollbackFor: cleanup writes (e.g. deleting an expired session) are kept
 * even when the request ends with a 401/400 ResponseStatusException.
 */
@Service
@Transactional(noRollbackFor = ResponseStatusException.class)
public class AuthService {

    private static final String TOKEN_PREFIX = "ns_";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PlotRepository plotRepository;
    private final AuthSessionRepository authSessionRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${nabta.reset-link-base-url:http://localhost:4200/reset-password}")
    private String resetLinkBaseUrl;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${nabta.session-ttl-hours:168}")
    private long sessionTtlHours;

    @Value("${nabta.reset-token-ttl-minutes:30}")
    private long resetTokenTtlMinutes;

    public AuthService(
            UserRepository userRepository,
            PlotRepository plotRepository,
            AuthSessionRepository authSessionRepository,
            PasswordResetTokenRepository passwordResetTokenRepository) {
        this.userRepository = userRepository;
        this.plotRepository = plotRepository;
        this.authSessionRepository = authSessionRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
    }

    // ------------------------------------------------------------------
    // Registration / login / logout
    // ------------------------------------------------------------------

    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }

        boolean isFirstUser = userRepository.count() == 0;

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPasswordHash(hashPassword(request.password()));
        user.setFarmName(request.farmName() != null ? request.farmName().trim() : "");
        user.setRole("FARMER");

        User saved = userRepository.save(user);

        if (isFirstUser) {
            claimUnassignedPlots(saved);
        }

        return mapToResponse(saved, false);
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!verifyPassword(request.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        return mapToResponse(user, true);
    }

    public void logout(String authHeader) {
        String token = extractBearerToken(authHeader);
        if (token != null) {
            authSessionRepository.deleteByTokenHash(sha256Hex(token));
        }
    }

    /** Active (non-expired) sessions of the authenticated user; the caller's own session is flagged. */
    @Transactional(readOnly = true)
    public List<SessionInfoResponse> listSessions(String authHeader, Long headerUserId) {
        Long userId = resolveAuthenticatedUserId(authHeader, headerUserId);
        String currentHash = sha256Hex(extractBearerToken(authHeader));
        return authSessionRepository
            .findByUserIdAndExpiresAtAfterOrderByCreatedAtDesc(userId, Instant.now())
            .stream()
            .map(s -> new SessionInfoResponse(s.getId(), s.getCreatedAt(), s.getExpiresAt(),
                s.getTokenHash().equals(currentHash)))
            .toList();
    }

    /** Revokes one session that belongs to the authenticated user. */
    public void revokeSession(String authHeader, Long headerUserId, Long sessionId) {
        Long userId = resolveAuthenticatedUserId(authHeader, headerUserId);
        authSessionRepository.deleteByIdAndUserId(sessionId, userId);
    }

    /** Revokes every session of the authenticated user except the one making the request. */
    public int revokeOtherSessions(String authHeader, Long headerUserId) {
        Long userId = resolveAuthenticatedUserId(authHeader, headerUserId);
        return authSessionRepository.deleteOthersByUserId(userId, sha256Hex(extractBearerToken(authHeader)));
    }

    /**
     * Resolves and validates the authenticated user ID from the Bearer token.
     * The token must exist and not be expired; if X-User-Id is also sent,
     * it must match the token owner (403 otherwise).
     */
    public Long resolveAuthenticatedUserId(String authHeader, Long headerUserId) {
        String token = extractBearerToken(authHeader);
        if (token == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing authentication token");
        }

        Optional<AuthSession> sessionOpt = authSessionRepository.findByTokenHash(sha256Hex(token));
        if (sessionOpt.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired session token");
        }

        AuthSession session = sessionOpt.get();
        if (Instant.now().isAfter(session.getExpiresAt())) {
            authSessionRepository.delete(session);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired session token");
        }

        Long tokenUserId = session.getUserId();
        if (!userRepository.existsById(tokenUserId)) {
            authSessionRepository.deleteAllByUserId(tokenUserId);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found");
        }

        if (headerUserId != null && !headerUserId.equals(tokenUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User ID mismatch with session token");
        }

        return tokenUserId;
    }

    // ------------------------------------------------------------------
    // Profile
    // ------------------------------------------------------------------

    public AuthResponse updateProfile(String authHeader, Long headerUserId, UpdateProfileRequest request) {
        Long userId = resolveAuthenticatedUserId(authHeader, headerUserId);
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        user.setFullName(request.fullName().trim());
        user.setFarmName(request.farmName() != null ? request.farmName().trim() : "");
        User saved = userRepository.save(user);

        // The token was just validated above, so it is returned unchanged.
        String existingToken = extractBearerToken(authHeader);
        return new AuthResponse(
            saved.getId(),
            saved.getFullName(),
            saved.getEmail(),
            saved.getFarmName(),
            saved.getRole(),
            existingToken
        );
    }

    // ------------------------------------------------------------------
    // Password reset
    // ------------------------------------------------------------------

    /**
     * Always completes silently (no account enumeration).
     * Issues a single-use token; any previous reset token for the user is invalidated.
     */
    public void sendPasswordResetLink(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            return;
        }

        String targetEmail = rawEmail.trim().toLowerCase();
        Optional<User> userOpt = userRepository.findByEmailIgnoreCase(targetEmail);
        if (userOpt.isEmpty()) {
            return;
        }

        User user = userOpt.get();
        Instant now = Instant.now();

        passwordResetTokenRepository.deleteExpired(now);
        passwordResetTokenRepository.deleteAllByUserId(user.getId());

        String rawToken = generateRandomToken();
        passwordResetTokenRepository.save(new PasswordResetToken(
            sha256Hex(rawToken),
            user.getId(),
            now,
            now.plus(Duration.ofMinutes(resetTokenTtlMinutes))));

        String encodedEmail = URLEncoder.encode(targetEmail, StandardCharsets.UTF_8);
        String encodedToken = URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
        String separator = resetLinkBaseUrl.contains("?") ? "&" : "?";
        String resetUrl = resetLinkBaseUrl + separator + "email=" + encodedEmail + "&token=" + encodedToken;

        if (mailSender != null && mailUsername != null && !mailUsername.isBlank()) {
            try {
                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setFrom(mailUsername);
                msg.setTo(targetEmail);
                msg.setSubject("Nabta Sahara - Password Reset");
                msg.setText("Use this link to reset your password (valid for "
                        + resetTokenTtlMinutes + " minutes):\n" + resetUrl);
                mailSender.send(msg);
                System.out.println("[Nabta Sahara] Reset email sent via SMTP to: " + targetEmail);
                return;
            } catch (Exception ex) {
                System.out.println("[Nabta Sahara] SMTP send skipped/failed (" + ex.getMessage() + "). Reset link: " + resetUrl);
                return;
            }
        }

        System.out.println("[Nabta Sahara] Password reset link for " + targetEmail + ": " + resetUrl);
    }

    /**
     * Requires a valid, unexpired, single-use token issued for this email.
     * Any failure returns the same 400 response (no account enumeration).
     * On success, all reset tokens and all active sessions of the user are revoked.
     */
    public void resetPassword(ResetPasswordRequest request) {
        String suppliedToken = request.token() != null ? request.token().trim() : "";
        if (suppliedToken.isEmpty()) {
            throw invalidResetToken();
        }

        PasswordResetToken entry = passwordResetTokenRepository.findByTokenHash(sha256Hex(suppliedToken))
            .orElseThrow(this::invalidResetToken);

        if (Instant.now().isAfter(entry.getExpiresAt())) {
            passwordResetTokenRepository.delete(entry);
            throw invalidResetToken();
        }

        User user = userRepository.findById(entry.getUserId())
            .orElseThrow(this::invalidResetToken);

        String requestEmail = request.email().trim();
        if (!user.getEmail().equalsIgnoreCase(requestEmail)) {
            throw invalidResetToken();
        }

        user.setPasswordHash(hashPassword(request.newPassword()));
        userRepository.save(user);

        passwordResetTokenRepository.deleteAllByUserId(user.getId());
        authSessionRepository.deleteAllByUserId(user.getId());
    }

    private ResponseStatusException invalidResetToken() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired reset token");
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private String extractBearerToken(String authHeader) {
        if (authHeader == null || authHeader.isBlank()) {
            return null;
        }
        String trimmed = authHeader.trim();
        if (trimmed.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String token = trimmed.substring(7).trim();
            return token.isEmpty() ? null : token;
        }
        return trimmed;
    }

    private void claimUnassignedPlots(User user) {
        List<Plot> orphanPlots = plotRepository.findByUserIsNull();
        if (!orphanPlots.isEmpty()) {
            for (Plot p : orphanPlots) {
                p.setUser(user);
            }
            plotRepository.saveAll(orphanPlots);
        }
    }

    private AuthResponse mapToResponse(User user, boolean issueToken) {
        String token = issueToken ? createSession(user.getId()) : null;
        return new AuthResponse(
            user.getId(),
            user.getFullName(),
            user.getEmail(),
            user.getFarmName(),
            user.getRole(),
            token
        );
    }

    private String createSession(Long userId) {
        Instant now = Instant.now();
        authSessionRepository.deleteExpired(now);

        String rawToken = TOKEN_PREFIX + generateRandomToken();
        authSessionRepository.save(new AuthSession(
            sha256Hex(rawToken),
            userId,
            now,
            now.plus(Duration.ofHours(sessionTtlHours))));

        return rawToken;
    }

    private String generateRandomToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private String hashPassword(String rawPassword) {
        try {
            byte[] salt = new byte[16];
            SECURE_RANDOM.nextBytes(salt);
            PBEKeySpec spec = new PBEKeySpec(rawPassword.toCharArray(), salt, 65536, 256);
            byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(salt) + ":" + Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            throw new IllegalStateException("Password hashing failed", e);
        }
    }

    private boolean verifyPassword(String rawPassword, String stored) {
        try {
            String[] parts = stored.split(":");
            if (parts.length != 2) return false;
            byte[] salt = Base64.getDecoder().decode(parts[0]);
            byte[] expected = Base64.getDecoder().decode(parts[1]);
            PBEKeySpec spec = new PBEKeySpec(rawPassword.toCharArray(), salt, 65536, 256);
            byte[] actual = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            return false;
        }
    }
}