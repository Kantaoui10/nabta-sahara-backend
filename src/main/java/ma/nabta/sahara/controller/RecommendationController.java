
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
            @Valid @RequestBody List<@Valid RecommendationRequest> requests) {

        return ResponseEntity.ok(
                recommendationService.synchronize(requests));
    }

    /**
     * Retrieves all saved recommendations,
     * ordered from newest to oldest.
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
     * Retrieves recommendations belonging to a specific plot.
     */
    @GetMapping("/plot/{plotId}")
    public ResponseEntity<List<RecommendationResponse>> getByPlot(
            @PathVariable Long plotId) {

        return ResponseEntity.ok(
                recommendationService.getByPlot(plotId));
    }

    /**
     * Updates the status of a recommendation.
     */
    @PatchMapping("/{id}/status")
    public ResponseEntity<RecommendationResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody RecommendationStatusRequest request) {

        return ResponseEntity.ok(
                recommendationService.updateStatus(id, request));
    }
}


