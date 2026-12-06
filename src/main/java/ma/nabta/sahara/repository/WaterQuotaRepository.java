package ma.nabta.sahara.repository;

import ma.nabta.sahara.entity.WaterQuota;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WaterQuotaRepository extends JpaRepository<WaterQuota, Long> {

    List<WaterQuota> findByUserIdOrderBySourceTypeAsc(Long userId);

    Optional<WaterQuota> findByUserIdAndSourceType(Long userId, String sourceType);
}
