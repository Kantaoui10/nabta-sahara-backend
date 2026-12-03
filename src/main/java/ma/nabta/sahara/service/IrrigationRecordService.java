package ma.nabta.sahara.service;

import ma.nabta.sahara.dto.irrigation.IrrigationRecordRequest;
import ma.nabta.sahara.dto.irrigation.IrrigationRecordResponse;

import ma.nabta.sahara.entity.Plot;
import ma.nabta.sahara.entity.IrrigationRecord;

import ma.nabta.sahara.exception.ResourceNotFoundException;

import ma.nabta.sahara.repository.PlotRepository;
import ma.nabta.sahara.repository.IrrigationRecordRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final PlotRepository plotRepository;

    public IrrigationRecordService(
            IrrigationRecordRepository irrigationRecordRepository,
            PlotRepository plotRepository) {
        this.irrigationRecordRepository = irrigationRecordRepository;
        this.plotRepository = plotRepository;
    }

    @Transactional(readOnly = true)
    public List<IrrigationRecordResponse> getAllRecords(Long userId) {
        requireUser(userId);
        return irrigationRecordRepository
                .findByPlot_User_IdOrderByIrrigationDateDesc(userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public IrrigationRecordResponse getRecordById(Long id, Long userId) {
        return mapToResponse(findOwnedRecordOrThrow(id, userId));
    }

    @Transactional(readOnly = true)
    public List<IrrigationRecordResponse> getRecordsByPlotId(Long plotId, Long userId) {
        Plot plot = findOwnedPlotOrThrow(plotId, userId);
        return irrigationRecordRepository
                .findByPlot_IdOrderByIrrigationDateDesc(plot.getId())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public IrrigationRecordResponse createRecord(IrrigationRecordRequest request, Long userId) {
        Plot plot = findOwnedPlotOrThrow(request.plotId(), userId);

        IrrigationRecord record = new IrrigationRecord();
        record.setPlot(plot);
        record.setIrrigationDate(request.irrigationDate());
        record.setDurationMinutes(request.durationMinutes());
        record.setWaterAmountLiters(request.waterAmountLiters());
        record.setIrrigationMethod(request.irrigationMethod());
        record.setSource(request.source());
        record.setRecommendationId(request.recommendationId());
        record.setNotes(request.notes());

        IrrigationRecord savedRecord = irrigationRecordRepository.save(record);
        return mapToResponse(savedRecord);
    }

    public void deleteRecord(Long id, Long userId) {
        IrrigationRecord record = findOwnedRecordOrThrow(id, userId);
        irrigationRecordRepository.delete(record);
    }

    private Plot findOwnedPlotOrThrow(Long plotId, Long userId) {
        requireUser(userId);
        return plotRepository.findByIdAndUser_Id(plotId, userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Plot not found with ID: " + plotId));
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