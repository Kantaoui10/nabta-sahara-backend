package ma.nabta.sahara.repository;

import ma.nabta.sahara.entity.Recommendation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RecommendationRepository
        extends JpaRepository<Recommendation, Long> {

    Optional<Recommendation> findByDeduplicationKey(
            String deduplicationKey);

    // Ownership-scoped lookup: returns empty when the recommendation's plot belongs to another user.
    Optional<Recommendation> findByIdAndPlot_User_Id(Long id, Long userId);

    // Used by the expiry check: all of a user's recommendations in a given status.
    List<Recommendation> findByPlot_User_IdAndStatus(Long userId, String status);

    List<Recommendation> findAllByOrderByCreatedAtDesc();

    List<Recommendation> findByPlot_User_IdOrderByCreatedAtDesc(Long userId);

    long countByPlot_User_Id(Long userId);

    List<Recommendation> findByPlot_IdOrderByCreatedAtDesc(
            Long plotId);

    void deleteByPlot_Id(Long plotId);
}