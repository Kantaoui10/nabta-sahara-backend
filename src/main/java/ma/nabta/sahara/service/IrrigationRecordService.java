package ma.nabta.sahara.service;

import ma.nabta.sahara.dto.irrigation.IrrigationRecordRequest;
import ma.nabta.sahara.dto.irrigation.IrrigationRecordResponse;

import ma.nabta.sahara.entity.Plot;
import ma.nabta.sahara.entity.IrrigationRecord;
import ma.nabta.sahara.entity.Recommendation;

import ma.nabta.sahara.enums.IrrigationRecordSource;

import ma.nabta.sahara.exception.ResourceNotFoundException;

import ma.nabta.sahara.repository.IrrigationRecordRepository;
import ma.nabta.sahara.repository.RecommendationRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Objects;

/**
 * Every operation is scoped to the authenticated user through the record's plot.
 * Records or plots owned by another user are reported as "not found" (404).
 */
@Service
@Transactional
public class IrrigationRecordService {

    private final IrrigationRecordRepository irrigationRecordRepository;
    private final RecommendationRepository recommendationRepository;
    private final NotificationService notificationService;
    private final WaterQuotaService waterQuotaService;
    private final AccessService access;

    public IrrigationRecordService(
            IrrigationRecordRepository irrigationRecordRepository,
            RecommendationRepository recommendationRepository,
            NotificationService notificationService,
            WaterQuotaService waterQuotaService,
            AccessService access) {
        this.irrigationRecordRepository = irrigationRecordRepository;
        this.recommendationRepository = recommendationRepository;
        this.notificationService = notificationService;
        this.waterQuotaService = waterQuotaService;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public List<IrrigationRecordResponse> getAllRecords(Long userId) {
        requireUser(userId);
        List<Long> plotIds = access.viewablePlotIds(userId);
        if (plotIds.isEmpty()) return List.of();
        return irrigationRecordRepository
                .findByPlot_IdInOrderByIrrigationDateDesc(plotIds)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public IrrigationRecordResponse getRecordById(Long id, Long userId) {
        return mapToResponse(findViewableRecordOrThrow(id, userId));
    }

    @Transactional(readOnly = true)
    public List<IrrigationRecordResponse> getRecordsByPlotId(Long plotId, Long userId) {
        requireUser(userId);
        Plot plot = access.requireView(plotId, userId);
        return irrigationRecordRepository
                .findByPlot_IdOrderByIrrigationDateDesc(plot.getId())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public IrrigationRecordResponse createRecord(IrrigationRecordRequest request, Long userId) {
        requireUser(userId);
        Plot plot = access.requireLogIrrigation(request.plotId(), userId);

        String linkedRecommendationId = resolveRecommendationLink(request, plot, userId);

        IrrigationRecord record = new IrrigationRecord();
        record.setPlot(plot);
        record.setIrrigationDate(request.irrigationDate());
        record.setDurationMinutes(request.durationMinutes());
        record.setWaterAmountLiters(request.waterAmountLiters());
        record.setIrrigationMethod(request.irrigationMethod());
        record.setSource(request.source());
        record.setRecommendationId(linkedRecommendationId);
        record.setNotes(request.notes());

        IrrigationRecord savedRecord = irrigationRecordRepository.save(record);

        notificationService.notifyUser(
                userId, "IRRIGATION", "LOW",
                "NOTIFICATIONS.IRRIGATION_DONE", null,
                plot.getName(),
                request.waterAmountLiters() == null ? null : request.waterAmountLiters().doubleValue(),
                savedRecord.getId());

        waterQuotaService.checkAfterRecord(userId, plot.getWaterSource());

        return mapToResponse(savedRecord);
    }

    public void deleteRecord(Long id, Long userId) {
        IrrigationRecord record = findOwnedRecordOrThrow(id, userId);
        irrigationRecordRepository.delete(record);
    }

    /**
     * MANUAL records never carry a recommendation link.
     * RECOMMENDATION records must reference an existing, non-expired recommendation
     * of the same user AND the same plot.
     */
    private String resolveRecommendationLink(IrrigationRecordRequest request, Plot plot, Long userId) {
        if (request.source() != IrrigationRecordSource.RECOMMENDATION) {
            return null;
        }

        String raw = request.recommendationId() != null ? request.recommendationId().trim() : "";

        if (raw.isEmpty()) {
            throw badRequest("recommendationId is required when source is RECOMMENDATION");
        }

        long recommendationId;
        try {
            recommendationId = Long.parseLong(raw);
        } catch (NumberFormatException exception) {
            throw badRequest("Invalid recommendationId: " + raw);
        }

        Recommendation recommendation = recommendationRepository
                .findByIdAndPlot_User_Id(recommendationId, userId)
                .orElseThrow(() -> badRequest("Recommendation not found: " + recommendationId));

        if (!recommendation.getPlot().getId().equals(plot.getId())) {
            throw badRequest("Recommendation " + recommendationId + " does not belong to plot " + plot.getId());
        }

        if ("EXPIRED".equals(recommendation.getStatus())) {
            throw badRequest("Recommendation " + recommendationId + " has expired");
        }

        return String.valueOf(recommendation.getId());
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private IrrigationRecord findViewableRecordOrThrow(Long id, Long userId) {
        requireUser(userId);
        IrrigationRecord r = irrigationRecordRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Irrigation record not found with ID: " + id));
        if (access.findViewable(r.getPlot().getId(), userId).isEmpty()) {
            throw new ResourceNotFoundException("Irrigation record not found with ID: " + id);
        }
        return r;
    }

    private IrrigationRecord findOwnedRecordOrThrow(Long id, Long userId) {
        requireUser(userId);
        return irrigationRecordRepository.findByIdAndPlot_User_Id(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Irrigation record not found with ID: " + id));
    }

    private void requireUser(Long userId) {
        Objects.requireNonNull(userId, "userId is required");
    }

    private IrrigationRecordResponse mapToResponse(IrrigationRecord record) {
        return new IrrigationRecordResponse(
                record.getId(),
                record.getPlot().getId(),
                record.getPlot().getName(),
                record.getIrrigationDate(),
                record.getDurationMinutes(),
                record.getWaterAmountLiters(),
                record.getIrrigationMethod(),
                record.getSource(),
                record.getRecommendationId(),
                record.getNotes(),
                record.getCreatedAt());
    }
}