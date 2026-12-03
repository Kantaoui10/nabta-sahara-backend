package ma.nabta.sahara.service;

import ma.nabta.sahara.dto.recommendation.RecommendationRequest;
import ma.nabta.sahara.dto.recommendation.RecommendationResponse;
import ma.nabta.sahara.dto.recommendation.RecommendationStatusRequest;

import ma.nabta.sahara.entity.Plot;
import ma.nabta.sahara.entity.Recommendation;

import ma.nabta.sahara.exception.ResourceNotFoundException;

import ma.nabta.sahara.repository.PlotRepository;
import ma.nabta.sahara.repository.RecommendationRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Objects;

/**
 * Every operation is scoped to the authenticated user through the recommendation's plot.
 * Foreign plots/recommendations are reported as "not found" (404).
 */
@Service
@Transactional
public class RecommendationService {

    private static final int MAX_SYNC_BATCH = 500;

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
     * The whole batch is one transaction: any invalid item rejects the batch.
     */
    public List<RecommendationResponse> synchronize(
            List<RecommendationRequest> requests,
            Long userId) {

        requireUser(userId);

        if (requests == null || requests.isEmpty()) {
            return List.of();
        }

        if (requests.size() > MAX_SYNC_BATCH) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Too many recommendations in one request (max " + MAX_SYNC_BATCH + ")");
        }

        return requests.stream()
                .map(request -> synchronizeOne(request, userId))
                .toList();
    }

    private RecommendationResponse synchronizeOne(
            RecommendationRequest request,
            Long userId) {

        Plot plot = findOwnedPlotOrThrow(request.plotId(), userId);

        String deduplicationKey = request.deduplicationKey().trim();

        // The key must belong to the plot it is sent for, otherwise a user could
        // reserve the keys of someone else's plot.
        if (!deduplicationKey.startsWith(plot.getId() + ":")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Deduplication key does not match plot " + plot.getId());
        }

        Recommendation recommendation = recommendationRepository
                .findByDeduplicationKey(deduplicationKey)
                .orElseGet(Recommendation::new);

        boolean isNew = recommendation.getId() == null;

        if (!isNew && !recommendation.getPlot().getId().equals(plot.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Deduplication key is already used by another plot");
        }

        if (isNew) {
            recommendation.setPlot(plot);
            recommendation.setDeduplicationKey(deduplicationKey);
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
     * Retrieves the user's saved recommendations, newest first.
     */
    @Transactional(readOnly = true)
    public List<RecommendationResponse> getAll(Long userId) {
        requireUser(userId);

        return recommendationRepository
                .findByPlot_User_IdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Retrieves recommendations belonging to one of the user's plots.
     */
    @Transactional(readOnly = true)
    public List<RecommendationResponse> getByPlot(Long plotId, Long userId) {
        Plot plot = findOwnedPlotOrThrow(plotId, userId);

        return recommendationRepository
                .findByPlot_IdOrderByCreatedAtDesc(plot.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Updates the status of one of the user's recommendations.
     */
    public RecommendationResponse updateStatus(
            Long recommendationId,
            RecommendationStatusRequest request,
            Long userId) {

        requireUser(userId);

        Recommendation recommendation = recommendationRepository
                .findByIdAndPlot_User_Id(recommendationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Recommendation not found: " + recommendationId));

        recommendation.setStatus(request.status());

        Recommendation saved = recommendationRepository.save(recommendation);

        return toResponse(saved);
    }

    private Plot findOwnedPlotOrThrow(Long plotId, Long userId) {
        requireUser(userId);
        return plotRepository.findByIdAndUser_Id(plotId, userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Plot not found: " + plotId));
    }

    private void requireUser(Long userId) {
        Objects.requireNonNull(userId, "userId is required");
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