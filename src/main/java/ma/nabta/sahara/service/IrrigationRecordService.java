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
    public List<IrrigationRecordResponse> getAllRecords() {
        return getAllRecords(null);
    }

    @Transactional(readOnly = true)
    public List<IrrigationRecordResponse> getAllRecords(Long userId) {
        List<IrrigationRecord> records = (userId == null)
                ? irrigationRecordRepository.findAllByOrderByIrrigationDateDesc()
                : irrigationRecordRepository.findByPlot_User_IdOrderByIrrigationDateDesc(userId);

        return records.stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public IrrigationRecordResponse getRecordById(Long id) {
        IrrigationRecord record = findRecordOrThrow(id);
        return mapToResponse(record);
    }

    @Transactional(readOnly = true)
    public List<IrrigationRecordResponse> getRecordsByPlotId(Long plotId) {
        findPlotOrThrow(plotId);
        return irrigationRecordRepository
                .findByPlot_IdOrderByIrrigationDateDesc(plotId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public IrrigationRecordResponse createRecord(IrrigationRecordRequest request) {
        Plot plot = findPlotOrThrow(request.plotId());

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

    public void deleteRecord(Long id) {
        IrrigationRecord record = findRecordOrThrow(id);
        irrigationRecordRepository.delete(record);
    }

    private Plot findPlotOrThrow(Long id) {
        return plotRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Plot not found with ID: " + id));
    }

    private IrrigationRecord findRecordOrThrow(Long id) {
        return irrigationRecordRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Irrigation record not found with ID: " + id));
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
