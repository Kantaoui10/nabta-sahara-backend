package ma.nabta.sahara.controller;

import ma.nabta.sahara.dto.plot.PlotRequest;
import ma.nabta.sahara.dto.plot.PlotResponse;
import ma.nabta.sahara.service.AuthService;
import ma.nabta.sahara.service.PlotService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/plots")
public class PlotController {

    private final PlotService plotService;
    private final AuthService authService;

    public PlotController(PlotService plotService, AuthService authService) {
        this.plotService = plotService;
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<List<PlotResponse>> getAllPlots(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        Long resolvedId = authService.resolveAuthenticatedUserId(authHeader, userId);
        return ResponseEntity.ok(plotService.getAllPlots(resolvedId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PlotResponse> getPlotById(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @PathVariable Long id) {
        Long resolvedId = authService.resolveAuthenticatedUserId(authHeader, userId);
        return ResponseEntity.ok(plotService.getPlotById(id, resolvedId));
    }

    @PostMapping
    public ResponseEntity<PlotResponse> createPlot(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @Valid @RequestBody PlotRequest request) {
        Long resolvedId = authService.resolveAuthenticatedUserId(authHeader, userId);
        PlotResponse createdPlot = plotService.createPlot(request, resolvedId);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdPlot);
    }

    @PutMapping("/{id}")
    public ResponseEntity<PlotResponse> updatePlot(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @PathVariable Long id,
            @Valid @RequestBody PlotRequest request) {
        Long resolvedId = authService.resolveAuthenticatedUserId(authHeader, userId);
        return ResponseEntity.ok(plotService.updatePlot(id, request, resolvedId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePlot(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @PathVariable Long id) {
        Long resolvedId = authService.resolveAuthenticatedUserId(authHeader, userId);
        plotService.deletePlot(id, resolvedId);
        return ResponseEntity.noContent().build();
    }
}