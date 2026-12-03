package ma.nabta.sahara.repository;

import ma.nabta.sahara.entity.Plot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlotRepository extends JpaRepository<Plot, Long> {
    List<Plot> findByUser_Id(Long userId);
    List<Plot> findByUserIsNull();
    long countByUser_Id(Long userId);
}
