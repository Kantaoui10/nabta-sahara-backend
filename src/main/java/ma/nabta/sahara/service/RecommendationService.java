
package ma.nabta.sahara.service;

import ma.nabta.sahara.dto.recommendation.RecommendationRequest;
import ma.nabta.sahara.dto.recommendation.RecommendationResponse;
import ma.nabta.sahara.dto.recommendation.RecommendationStatusRequest;

import ma.nabta.sahara.entity.Plot;
import ma.nabta.sahara.entity.Recommendation;

import ma.nabta.sahara.repository.PlotRepository;
import ma.nabta.sahara.repository.RecommendationRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class RecommendationService {

    private final RecommendationRepository recommendationRepository;
    private final PlotRepository plotRepository;

    public RecommendationService(
            RecommendationRepository recommendationRepository,
            PlotRepository plotRepository) {

        this.recommendationRepository = recommendationRepository;
        this.plotRepository = plotRepository;
    }

    /**
     * Synchronizes generated recommendations with the database.
     * Existing records keep their current status.
     */
    public List<RecommendationResponse> synchronize(
            List<RecommendationRequest> requests) {

        return requests.stream()
                .map(this::synchronizeOne)
                .toList();
    }

    private RecommendationResponse synchronizeOne(
            RecommendationRequest request) {

        Plot plot = plotRepository.findById(request.plotId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Plot not found: " + request.plotId()));

        Recommendation recommendation = recommendationRepository
                .findByDeduplicationKey(request.deduplicationKey())
                .orElseGet(Recommendation::new);

        boolean isNew = recommendation.getId() == null;

        if (isNew) {
            recommendation.setPlot(plot);

            recommendation.setDeduplicationKey(
                    request.deduplicationKey());

            recommendation.setStatus("PENDING");
        }

        recommendation.setType(request.type());
        recommendation.setPriority(request.priority());
        recommendation.setTitleKey(request.titleKey());
        recommendation.setDescriptionKey(request.descriptionKey());
        recommendation.setActionKey(request.actionKey());

        recommendation.setCityId(request.cityId());
        recommendation.setCityNameKey(request.cityNameKey());

        recommendation.setCrop(plot.getCrop());
        recommendation.setGrowthStage(plot.getGrowthStage());
        recommendation.setRegion(plot.getRegion());

        recommendation.setTemperatureC(request.temperatureC());
        recommendation.setHumidityPercent(request.humidityPercent());
        recommendation.setWindSpeedKmh(request.windSpeedKmh());
        recommendation.setRainProbability(request.rainProbability());
        recommendation.setEvaporationMm(request.evaporationMm());

        Recommendation saved = recommendationRepository.save(recommendation);

        return toResponse(saved);
    }

    /**
     * Retrieves all saved recommendations,
     * ordered from newest to oldest.
     */
    @Transactional(readOnly = true)
    public List<RecommendationResponse> getAll() {
        return getAll(null);
    }

    @Transactional(readOnly = true)
    public List<RecommendationResponse> getAll(Long userId) {
        List<Recommendation> list = (userId == null)
                ? recommendationRepository.findAllByOrderByCreatedAtDesc()
                : recommendationRepository.findByPlot_User_IdOrderByCreatedAtDesc(userId);

        return list.stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Retrieves recommendations belonging to one plot.
     */
    @Transactional(readOnly = true)
    public List<RecommendationResponse> getByPlot(Long plotId) {

        if (!plotRepository.existsById(plotId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Plot not found: " + plotId);
        }

        return recommendationRepository
                .findByPlot_IdOrderByCreatedAtDesc(plotId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Updates the status of a saved recommendation.
     */
    public RecommendationResponse updateStatus(
            Long recommendationId,
            RecommendationStatusRequest request) {

        Recommendation recommendation = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Recommendation not found: "
                                + recommendationId));

        recommendation.setStatus(request.status());

        Recommendation saved = recommendationRepository.save(recommendation);

        return toResponse(saved);
    }

    /**
     * Converts an entity into its response DTO.
     */
    private RecommendationResponse toResponse(
            Recommendation recommendation) {

        Plot plot = recommendation.getPlot();

        return new RecommendationResponse(
                recommendation.getId(),
                plot.getId(),
                plot.getName(),
                recommendation.getRegion(),
                recommendation.getCityId(),
                recommendation.getCityNameKey(),
                recommendation.getCrop(),
                recommendation.getGrowthStage(),
                recommendation.getType(),
                recommendation.getPriority(),
                recommendation.getStatus(),
                recommendation.getTitleKey(),
                recommendation.getDescriptionKey(),
                recommendation.getActionKey(),
                recommendation.getTemperatureC(),
                recommendation.getHumidityPercent(),
                recommendation.getWindSpeedKmh(),
                recommendation.getRainProbability(),
                recommendation.getEvaporationMm(),
                recommendation.getCreatedAt(),
                recommendation.getUpdatedAt());
    }
}

