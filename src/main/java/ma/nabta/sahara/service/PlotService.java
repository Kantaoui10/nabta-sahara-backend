package ma.nabta.sahara.service;

import ma.nabta.sahara.dto.plot.PlotRequest;
import ma.nabta.sahara.dto.plot.PlotResponse;
import ma.nabta.sahara.entity.Plot;
import ma.nabta.sahara.entity.User;
import ma.nabta.sahara.exception.ResourceNotFoundException;
import ma.nabta.sahara.repository.IrrigationRecordRepository;
import ma.nabta.sahara.repository.PlotRepository;
import ma.nabta.sahara.repository.RecommendationRepository;
import ma.nabta.sahara.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class PlotService {

    private final PlotRepository plotRepository;
    private final IrrigationRecordRepository irrigationRecordRepository;
    private final RecommendationRepository recommendationRepository;
    private final UserRepository userRepository;

    public PlotService(
            PlotRepository plotRepository,
            IrrigationRecordRepository irrigationRecordRepository,
            RecommendationRepository recommendationRepository,
            UserRepository userRepository) {
        this.plotRepository = plotRepository;
        this.irrigationRecordRepository = irrigationRecordRepository;
        this.recommendationRepository = recommendationRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<PlotResponse> getAllPlots(Long userId) {
        List<Plot> plots = (userId != null)
                ? plotRepository.findByUser_Id(userId)
                : plotRepository.findAll();
        return plots.stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PlotResponse getPlotById(Long id) {
        Plot plot = findPlotOrThrow(id);
        return mapToResponse(plot);
    }

    public PlotResponse createPlot(PlotRequest request, Long userId) {
        Plot plot = new Plot();
        mapRequestToEntity(request, plot);

        if (userId != null) {
            User owner = userRepository.findById(userId).orElse(null);
            plot.setUser(owner);
        }

        Plot savedPlot = plotRepository.save(plot);
        return mapToResponse(savedPlot);
    }

    public PlotResponse updatePlot(Long id, PlotRequest request) {
        Plot plot = findPlotOrThrow(id);
        mapRequestToEntity(request, plot);
        Plot updatedPlot = plotRepository.save(plot);
        return mapToResponse(updatedPlot);
    }

    public void deletePlot(Long id) {
        Plot plot = findPlotOrThrow(id);
        recommendationRepository.deleteByPlot_Id(id);
        irrigationRecordRepository.deleteByPlot_Id(id);
        plotRepository.delete(plot);
    }

    private Plot findPlotOrThrow(Long id) {
        return plotRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Plot not found with ID: " + id));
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
                plot.getGrowthStage());
    }
}
