package ma.nabta.sahara.controller;

import ma.nabta.sahara.dto.water.WaterQuotaRequest;
import ma.nabta.sahara.dto.water.WaterQuotaResponse;
import ma.nabta.sahara.service.AuthService;
import ma.nabta.sahara.service.WaterQuotaService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/water-quotas")
public class WaterQuotaController {

    private final WaterQuotaService service;
    private final AuthService authService;

    public WaterQuotaController(WaterQuotaService service, AuthService authService) {
        this.service = service;
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<List<WaterQuotaResponse>> list(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ResponseEntity.ok(service.list(authService.resolveAuthenticatedUserId(authHeader, userId)));
    }

    @PutMapping
    public ResponseEntity<WaterQuotaResponse> upsert(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @Valid @RequestBody WaterQuotaRequest request) {
        return ResponseEntity.ok(service.upsert(authService.resolveAuthenticatedUserId(authHeader, userId), request));
    }

    @DeleteMapping("/{sourceType}")
    public ResponseEntity<Void> delete(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @PathVariable String sourceType) {
        service.delete(authService.resolveAuthenticatedUserId(authHeader, userId), sourceType);
        return ResponseEntity.noContent().build();
    }
}
