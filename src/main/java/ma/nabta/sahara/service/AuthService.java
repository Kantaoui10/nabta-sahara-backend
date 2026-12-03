package ma.nabta.sahara.service;


import ma.nabta.sahara.dto.auth.ResetPasswordRequest;
import ma.nabta.sahara.dto.auth.AuthResponse;
import ma.nabta.sahara.dto.auth.LoginRequest;
import ma.nabta.sahara.dto.auth.RegisterRequest;
import ma.nabta.sahara.dto.auth.UpdateProfileRequest;
import ma.nabta.sahara.entity.Plot;
import ma.nabta.sahara.entity.User;
import ma.nabta.sahara.repository.PlotRepository;
import ma.nabta.sahara.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Transactional
public class AuthService {
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.mail.javamail.JavaMailSender mailSender;

    @org.springframework.beans.factory.annotation.Value("${nabta.reset-link-base-url:http://localhost:4200/reset-password}")
    private String resetLinkBaseUrl;

    @org.springframework.beans.factory.annotation.Value("${spring.mail.username:}")
    private String mailUsername;

    private record ResetTokenEntry(String email, java.time.Instant expiresAt) {}
    private final java.util.concurrent.ConcurrentHashMap<String, ResetTokenEntry> resetTokens = new java.util.concurrent.ConcurrentHashMap<>();

    private final UserRepository userRepository;
    private final PlotRepository plotRepository;
    private final Map<String, Long> activeTokens = new ConcurrentHashMap<>();

    public AuthService(UserRepository userRepository, PlotRepository plotRepository) {
        this.userRepository = userRepository;
        this.plotRepository = plotRepository;
    }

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
            activeTokens.remove(token);
        }
    }

    /**
     * Resolves and validates the authenticated user ID from Bearer token.
     * If a Bearer token is supplied, it must be valid; if a headerUserId is also sent,
     * it must match the token owner (403 otherwise).
     */
    public Long resolveAuthenticatedUserId(String authHeader, Long headerUserId) {
        String token = extractBearerToken(authHeader);
        if (token == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing authentication token");
        }
        Long tokenUserId = activeTokens.get(token);
        if (tokenUserId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired session token");
        }
        if (!userRepository.existsById(tokenUserId)) {
            activeTokens.remove(token);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found");
        }
        if (headerUserId != null && !headerUserId.equals(tokenUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User ID mismatch with session token");
        }
        return tokenUserId;
    }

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
        String token = null;
        if (issueToken) {
            token = "ns-" + user.getId() + "-" + UUID.randomUUID();
            activeTokens.put(token, user.getId());
        }
        return new AuthResponse(
            user.getId(),
            user.getFullName(),
            user.getEmail(),
            user.getFarmName(),
            user.getRole(),
            token
        );
    }

    private String hashPassword(String rawPassword) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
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

    public AuthResponse updateProfile(String authHeader, Long headerUserId, UpdateProfileRequest request) {
        Long userId = resolveAuthenticatedUserId(authHeader, headerUserId);
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        user.setFullName(request.fullName().trim());
        user.setFarmName(request.farmName() != null ? request.farmName().trim() : "");
        User saved = userRepository.save(user);

        String existingToken = extractBearerToken(authHeader);
        if (existingToken != null && activeTokens.containsKey(existingToken)) {
            return new AuthResponse(
                saved.getId(),
                saved.getFullName(),
                saved.getEmail(),
                saved.getFarmName(),
                saved.getRole(),
                existingToken
            );
        }
        return mapToResponse(saved, true);
    }

    public void sendPasswordResetLink(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) return;
        String targetEmail = rawEmail.trim().toLowerCase();
        var userOpt = userRepository.findByEmailIgnoreCase(targetEmail);
        if (userOpt.isEmpty()) {
            return;
        }

        String token = java.util.UUID.randomUUID().toString();
        resetTokens.put(token, new ResetTokenEntry(targetEmail, java.time.Instant.now().plusSeconds(1800)));

        String encodedEmail = java.net.URLEncoder.encode(targetEmail, java.nio.charset.StandardCharsets.UTF_8);
        String encodedToken = java.net.URLEncoder.encode(token, java.nio.charset.StandardCharsets.UTF_8);
        String separator = resetLinkBaseUrl.contains("?") ? "&" : "?";
        String resetUrl = resetLinkBaseUrl + separator + "email=" + encodedEmail + "&token=" + encodedToken;

        if (mailSender != null && mailUsername != null && !mailUsername.isBlank()) {
            try {
                org.springframework.mail.SimpleMailMessage msg = new org.springframework.mail.SimpleMailMessage();
                msg.setFrom(mailUsername);
                msg.setTo(targetEmail);
                msg.setSubject("Nabta Sahara - Password Reset");
                msg.setText("Use this link to reset your password (valid for 30 minutes):\n" + resetUrl);
                mailSender.send(msg); System.out.println("[Nabta Sahara] Reset email sent via SMTP to: " + targetEmail);
                return;
            } catch (Exception ex) {
                System.out.println("[Nabta Sahara] SMTP send skipped/failed (" + ex.getMessage() + "). Reset link: " + resetUrl);
                return;
            }
        }

        System.out.println("[Nabta Sahara] Password reset link for " + targetEmail + ": " + resetUrl);
    }

    public void resetPassword(ResetPasswordRequest request) {
        String targetEmail = request.email().trim().toLowerCase();
        var user = userRepository.findByEmailIgnoreCase(targetEmail)
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "Email not found"));

        String suppliedToken = request.token() != null ? request.token().trim() : "";
        if (!suppliedToken.isEmpty()) {
            ResetTokenEntry entry = resetTokens.get(suppliedToken);
            if (entry == null || java.time.Instant.now().isAfter(entry.expiresAt()) || !entry.email().equalsIgnoreCase(targetEmail)) {
                throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "Invalid or expired reset token");
            }
            resetTokens.remove(suppliedToken);
        }

        user.setPasswordHash(hashPassword(request.newPassword()));
        userRepository.save(user);
    }
}
