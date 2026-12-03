package ma.nabta.sahara.service;

import ma.nabta.sahara.dto.dashboard.DashboardSummaryResponse;
import ma.nabta.sahara.dto.irrigation.IrrigationRecordResponse;
import ma.nabta.sahara.entity.IrrigationRecord;
import ma.nabta.sahara.repository.IrrigationRecordRepository;
import ma.nabta.sahara.repository.PlotRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class DashboardService {

    private final PlotRepository plotRepository;
    private final IrrigationRecordRepository irrigationRecordRepository;

    public DashboardService(
            PlotRepository plotRepository,
            IrrigationRecordRepository irrigationRecordRepository) {
        this.plotRepository = plotRepository;
        this.irrigationRecordRepository = irrigationRecordRepository;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary() {
        return getSummary(null);
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary(Long userId) {
        if (userId == null) {
            long totalPlots = plotRepository.count();
            long totalRecords = irrigationRecordRepository.count();
            BigDecimal totalWater = irrigationRecordRepository.sumWaterConsumed();
            long irrigatedPlots = irrigationRecordRepository.countDistinctIrrigatedPlots();
            IrrigationRecordResponse lastIrrigation = irrigationRecordRepository
                    .findTopByOrderByIrrigationDateDesc()
                    .map(this::mapToResponse)
                    .orElse(null);

            return new DashboardSummaryResponse(
                    totalPlots,
                    totalRecords,
                    totalWater,
                    irrigatedPlots,
                    lastIrrigation);
        }

        long totalPlots = plotRepository.countByUser_Id(userId);
        long totalRecords = irrigationRecordRepository.countByPlot_User_Id(userId);
        BigDecimal totalWater = irrigationRecordRepository.sumWaterConsumedByUserId(userId);
        long irrigatedPlots = irrigationRecordRepository.countDistinctIrrigatedPlotsByUserId(userId);
        IrrigationRecordResponse lastIrrigation = irrigationRecordRepository
                .findTopByPlot_User_IdOrderByIrrigationDateDesc(userId)
                .map(this::mapToResponse)
                .orElse(null);

        return new DashboardSummaryResponse(
                totalPlots,
                totalRecords,
                totalWater,
                irrigatedPlots,
                lastIrrigation);
    }

    private IrrigationRecordResponse mapToResponse(
            IrrigationRecord record) {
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
