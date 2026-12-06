package ma.nabta.sahara.service;

import ma.nabta.sahara.dto.plot.PlotRequest;
import ma.nabta.sahara.dto.plot.PlotResponse;
import ma.nabta.sahara.entity.Plot;
import ma.nabta.sahara.entity.User;
import ma.nabta.sahara.exception.ResourceNotFoundException;
import ma.nabta.sahara.repository.IrrigationRecordRepository;
import ma.nabta.sahara.repository.PlotMemberRepository;
import ma.nabta.sahara.repository.PlotRepository;
import ma.nabta.sahara.repository.RecommendationRepository;
import ma.nabta.sahara.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * Every operation is scoped to the authenticated user.
 * A plot owned by another user is reported as "not found" (404), never 403,
 * so its existence is not disclosed.
 */
@Service
@Transactional
public class PlotService {

    private final PlotRepository plotRepository;
    private final IrrigationRecordRepository irrigationRecordRepository;
    private final RecommendationRepository recommendationRepository;
    private final UserRepository userRepository;
    private final AccessService access;
    private final PlotMemberRepository memberRepository;

    public PlotService(
            PlotRepository plotRepository,
            IrrigationRecordRepository irrigationRecordRepository,
            RecommendationRepository recommendationRepository,
            UserRepository userRepository,
            AccessService access,
            PlotMemberRepository memberRepository) {
        this.plotRepository = plotRepository;
        this.irrigationRecordRepository = irrigationRecordRepository;
        this.recommendationRepository = recommendationRepository;
        this.userRepository = userRepository;
        this.access = access;
        this.memberRepository = memberRepository;
    }

    @Transactional(readOnly = true)
    public List<PlotResponse> getAllPlots(Long userId) {
        requireUser(userId);
        return access.viewablePlots(userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PlotResponse getPlotById(Long id, Long userId) {
        requireUser(userId);
        return mapToResponse(access.requireView(id, userId));
    }

    public PlotResponse createPlot(PlotRequest request, Long userId) {
        requireUser(userId);

        User owner = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User not found with ID: " + userId));

        Plot plot = new Plot();
        mapRequestToEntity(request, plot);
        plot.setUser(owner);

        Plot savedPlot = plotRepository.save(plot);
        return mapToResponse(savedPlot);
    }

    public PlotResponse updatePlot(Long id, PlotRequest request, Long userId) {
        requireUser(userId);
        Plot plot = access.requireEdit(id, userId);
        mapRequestToEntity(request, plot);
        Plot updatedPlot = plotRepository.save(plot);
        return mapToResponse(updatedPlot);
    }

    public void deletePlot(Long id, Long userId) {
        requireUser(userId);
        Plot plot = access.requireEdit(id, userId);
        memberRepository.deleteByPlot_Id(plot.getId());
        recommendationRepository.deleteByPlot_Id(plot.getId());
        irrigationRecordRepository.deleteByPlot_Id(plot.getId());
        plotRepository.delete(plot);
    }

    private void requireUser(Long userId) {
        Objects.requireNonNull(userId, "userId is required");
    }

    private void mapRequestToEntity(PlotRequest request, Plot plot) {
        plot.setName(request.name());
        plot.setRegion(request.region());
        plot.setCrop(request.crop());
        plot.setAreaM2(request.areaM2());
        plot.setTemperatureC(request.temperatureC());
        plot.setSoil(request.soil());
        plot.setIrrigation(request.irrigation());
        plot.setGrowthStage(request.growthStage());
        plot.setPlantingDate(request.plantingDate());
        plot.setWaterSource(blankToNull(request.waterSource()));
        plot.setFlowRateLph(request.flowRateLph());
        plot.setBoundary(request.boundary() == null || request.boundary().isBlank() ? null : request.boundary().trim());
    }

    private PlotResponse mapToResponse(Plot plot) {
        return new PlotResponse(
                plot.getId(),
                plot.getName(),
                plot.getRegion(),
                plot.getCrop(),
                plot.getAreaM2(),
                plot.getTemperatureC(),
                plot.getSoil(),
                plot.getIrrigation(),
                plot.getGrowthStage(),
                plot.getPlantingDate(),
                plot.getWaterSource(),
                plot.getFlowRateLph(),
                plot.getBoundary());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim().toUpperCase();
    }
}