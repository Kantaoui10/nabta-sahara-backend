package ma.nabta.sahara.controller;

import jakarta.validation.Valid;

import ma.nabta.sahara.dto.irrigation.IrrigationRecordRequest;
import ma.nabta.sahara.dto.irrigation.IrrigationRecordResponse;

import ma.nabta.sahara.service.AuthService;
import ma.nabta.sahara.service.IrrigationRecordService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/irrigation-records")
public class IrrigationRecordController {

    private final IrrigationRecordService irrigationRecordService;
    private final AuthService authService;

    public IrrigationRecordController(
            IrrigationRecordService irrigationRecordService,
            AuthService authService) {
        this.irrigationRecordService = irrigationRecordService;
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<List<IrrigationRecordResponse>> getAllRecords(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        Long resolvedId = authService.resolveAuthenticatedUserId(authHeader, userId);
        return ResponseEntity.ok(
                irrigationRecordService.getAllRecords(resolvedId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<IrrigationRecordResponse> getRecordById(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @PathVariable Long id) {
        authService.resolveAuthenticatedUserId(authHeader, userId);
        return ResponseEntity.ok(
                irrigationRecordService.getRecordById(id));
    }

    @GetMapping("/plot/{plotId}")
    public ResponseEntity<List<IrrigationRecordResponse>> getRecordsByPlotId(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @PathVariable Long plotId) {
        authService.resolveAuthenticatedUserId(authHeader, userId);
        return ResponseEntity.ok(
                irrigationRecordService.getRecordsByPlotId(plotId));
    }

    @PostMapping
    public ResponseEntity<IrrigationRecordResponse> createRecord(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @Valid @RequestBody IrrigationRecordRequest request) {
        authService.resolveAuthenticatedUserId(authHeader, userId);
        IrrigationRecordResponse createdRecord = irrigationRecordService.createRecord(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(createdRecord);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteRecord(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @PathVariable Long id) {
        authService.resolveAuthenticatedUserId(authHeader, userId);
        irrigationRecordService.deleteRecord(id);
        return ResponseEntity.noContent().build();
    }
}
