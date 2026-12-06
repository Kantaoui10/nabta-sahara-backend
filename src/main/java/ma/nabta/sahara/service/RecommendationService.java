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

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Every operation is scoped to the authenticated user through the recommendation's plot.
 * Foreign plots/recommendations are reported as "not found" (404).
 *
 * Lifecycle: PENDING -> APPLIED | DISMISSED (user) or EXPIRED (server only).
 * A PENDING recommendation becomes EXPIRED when it is no longer current:
 *  - weather (HEAT/WIND/RAIN): its key date is before today (Africa/Casablanca);
 *  - CROP: its key stage differs from the plot's current growth stage.
 * APPLIED and DISMISSED recommendations are history and are never touched.
 */
@Service
@Transactional
public class RecommendationService {

    private static final int MAX_SYNC_BATCH = 500;

    private static final ZoneId FARM_ZONE = ZoneId.of("Africa/Casablanca");

    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_EXPIRED = "EXPIRED";
    private static final String TYPE_CROP = "CROP";

    private final RecommendationRepository recommendationRepository;
    private final PlotRepository plotRepository;
    private final NotificationService notificationService;

    public RecommendationService(
            RecommendationRepository recommendationRepository,
            PlotRepository plotRepository,
            NotificationService notificationService) {

        this.recommendationRepository = recommendationRepository;
        this.plotRepository = plotRepository;
        this.notificationService = notificationService;
    }

    /**
     * Synchronizes generated recommendations with the database, then expires
     * the user's outdated pending recommendations.
     * The whole batch is one transaction: any invalid item rejects the batch.
     */
    public List<RecommendationResponse> synchronize(
            List<RecommendationRequest> requests,
            Long userId) {

        requireUser(userId);

        if (requests == null || requests.isEmpty()) {
            expireOutdated(userId);
            return List.of();
        }

        if (requests.size() > MAX_SYNC_BATCH) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Too many recommendations in one request (max " + MAX_SYNC_BATCH + ")");
        }

        List<RecommendationResponse> result = requests.stream()
                .map(request -> synchronizeOne(request, userId))
                .toList();

        expireOutdated(userId);

        return result;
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
            recommendation.setStatus(STATUS_PENDING);
        } else if (STATUS_EXPIRED.equals(recommendation.getStatus())) {
            // Being submitted again means it is current again
            // (e.g. the plot's growth stage was set back). Revive it.
            recommendation.setStatus(STATUS_PENDING);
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

        if (isNew) {
            // One in-app notification per brand-new recommendation (the dedup key prevents repeats).
            notificationService.notifyUser(
                    userId, "RECOMMENDATION", request.priority(),
                    request.titleKey(), request.descriptionKey(),
                    plot.getName(), null, saved.getId());
        }

        return toResponse(saved);
    }

    /**
     * Retrieves the user's saved recommendations, newest first.
     * Outdated pending recommendations are expired first, so every page
     * (dashboard included) sees the same, current statuses.
     */
    public List<RecommendationResponse> getAll(Long userId) {
        requireUser(userId);

        expireOutdated(userId);

        return recommendationRepository
                .findByPlot_User_IdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Retrieves recommendations belonging to one of the user's plots.
     */
    public List<RecommendationResponse> getByPlot(Long plotId, Long userId) {
        Plot plot = findOwnedPlotOrThrow(plotId, userId);

        expireOutdated(userId);

        return recommendationRepository
                .findByPlot_IdOrderByCreatedAtDesc(plot.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Updates the status of one of the user's recommendations.
     * Expired recommendations are read-only.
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

        if (STATUS_EXPIRED.equals(recommendation.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Recommendation has expired and can no longer be changed");
        }

        recommendation.setStatus(request.status());

        Recommendation saved = recommendationRepository.save(recommendation);

        return toResponse(saved);
    }

    // ------------------------------------------------------------------
    // Expiry
    // ------------------------------------------------------------------

    private void expireOutdated(Long userId) {
        LocalDate today = LocalDate.now(FARM_ZONE);

        List<Recommendation> pending = recommendationRepository
                .findByPlot_User_IdAndStatus(userId, STATUS_PENDING);

        List<Recommendation> changed = new ArrayList<>();

        for (Recommendation recommendation : pending) {
            if (isOutdated(recommendation, today)) {
                recommendation.setStatus(STATUS_EXPIRED);
                changed.add(recommendation);
            }
        }

        if (!changed.isEmpty()) {
            recommendationRepository.saveAll(changed);
        }
    }

    /**
     * Keys look like "{plotId}:{TYPE}:{yyyy-MM-dd}" for weather recommendations
     * and "{plotId}:CROP:{GROWTH_STAGE}" for crop recommendations.
     * Anything that does not match is left untouched.
     */
    private boolean isOutdated(Recommendation recommendation, LocalDate today) {
        String key = recommendation.getDeduplicationKey();

        if (key == null) {
            return false;
        }

        String[] parts = key.split(":", 3);

        if (parts.length < 3) {
            return false;
        }

        String type = parts[1];
        String suffix = parts[2];

        if (TYPE_CROP.equals(type)) {
            String currentStage = normalizeStage(recommendation.getPlot().getGrowthStage());
            return !suffix.equalsIgnoreCase(currentStage);
        }

        try {
            return LocalDate.parse(suffix).isBefore(today);
        } catch (DateTimeParseException exception) {
            return false;
        }
    }

    // Mirrors RecommendationsService.getGrowthStage() in the frontend.
    private String normalizeStage(String stage) {
        if (stage == null || stage.isBlank()) {
            return "UNSPECIFIED";
        }
        return stage.trim().toUpperCase(Locale.ROOT);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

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