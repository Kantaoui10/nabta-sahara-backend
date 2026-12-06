package ma.nabta.sahara.repository;

import ma.nabta.sahara.entity.PlotMember;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlotMemberRepository extends JpaRepository<PlotMember, Long> {

    List<PlotMember> findByUserId(Long userId);

    List<PlotMember> findByPlot_Id(Long plotId);

    Optional<PlotMember> findByPlot_IdAndUserId(Long plotId, Long userId);

    void deleteByPlot_Id(Long plotId);
}
