package ma.nabta.sahara.controller;

import ma.nabta.sahara.dto.notification.NotificationResponse;
import ma.nabta.sahara.service.AuthService;
import ma.nabta.sahara.service.NotificationService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final AuthService authService;

    public NotificationController(NotificationService notificationService, AuthService authService) {
        this.notificationService = notificationService;
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<List<NotificationResponse>> list(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        Long userId = authService.resolveAuthenticatedUserId(authHeader, null);
        return ResponseEntity.ok(notificationService.list(userId));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<Map<String, Long>> unreadCount(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        Long userId = authService.resolveAuthenticatedUserId(authHeader, null);
        return ResponseEntity.ok(Map.of("count", notificationService.unreadCount(userId)));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<NotificationResponse> markRead(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable Long id) {
        Long userId = authService.resolveAuthenticatedUserId(authHeader, null);
        return ResponseEntity.ok(notificationService.markRead(id, userId));
    }

    @PostMapping("/read-all")
    public ResponseEntity<Map<String, Integer>> markAllRead(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        Long userId = authService.resolveAuthenticatedUserId(authHeader, null);
        return ResponseEntity.ok(Map.of("updated", notificationService.markAllRead(userId)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable Long id) {
        Long userId = authService.resolveAuthenticatedUserId(authHeader, null);
        notificationService.delete(id, userId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Map<String, Integer>> clear(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        Long userId = authService.resolveAuthenticatedUserId(authHeader, null);
        return ResponseEntity.ok(Map.of("deleted", notificationService.clear(userId)));
    }
}
