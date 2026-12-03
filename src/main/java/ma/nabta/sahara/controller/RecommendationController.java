package ma.nabta.sahara.controller;

import jakarta.validation.Valid;

import ma.nabta.sahara.dto.recommendation.RecommendationRequest;
import ma.nabta.sahara.dto.recommendation.RecommendationResponse;
import ma.nabta.sahara.dto.recommendation.RecommendationStatusRequest;

import ma.nabta.sahara.service.AuthService;
import ma.nabta.sahara.service.RecommendationService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/recommendations")
@CrossOrigin(origins = "http://localhost:4200")
public class RecommendationController {

    private final RecommendationService recommendationService;
    private final AuthService authService;

    public RecommendationController(RecommendationService recommendationService, AuthService authService) {
        this.recommendationService = recommendationService;
        this.authService = authService;
    }

    /**
     * Synchronizes generated recommendations with the database.
     */
    @PostMapping("/sync")
    public ResponseEntity<List<RecommendationResponse>> synchronize(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @Valid @RequestBody List<@Valid RecommendationRequest> requests) {
        Long resolvedId = authService.resolveAuthenticatedUserId(authHeader, userId);
        return ResponseEntity.ok(
                recommendationService.synchronize(requests, resolvedId));
    }

    /**
     * Retrieves the user's saved recommendations, newest first.
     */
    @GetMapping
    public ResponseEntity<List<RecommendationResponse>> getAll(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        Long resolvedId = authService.resolveAuthenticatedUserId(authHeader, userId);
        return ResponseEntity.ok(
                recommendationService.getAll(resolvedId));
    }

    /**
     * Retrieves recommendations belonging to one of the user's plots.
     */
    @GetMapping("/plot/{plotId}")
    public ResponseEntity<List<RecommendationResponse>> getByPlot(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @PathVariable Long plotId) {
        Long resolvedId = authService.resolveAuthenticatedUserId(authHeader, userId);
        return ResponseEntity.ok(
                recommendationService.getByPlot(plotId, resolvedId));
    }

    /**
     * Updates the status of one of the user's recommendations.
     */
    @PatchMapping("/{id}/status")
    public ResponseEntity<RecommendationResponse> updateStatus(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @PathVariable Long id,
            @Valid @RequestBody RecommendationStatusRequest request) {
        Long resolvedId = authService.resolveAuthenticatedUserId(authHeader, userId);
        return ResponseEntity.ok(
                recommendationService.updateStatus(id, request, resolvedId));
    }
}