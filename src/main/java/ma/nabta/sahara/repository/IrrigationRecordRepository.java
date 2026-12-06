package ma.nabta.sahara.repository;

import ma.nabta.sahara.entity.IrrigationRecord;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface IrrigationRecordRepository
        extends JpaRepository<IrrigationRecord, Long> {

    List<IrrigationRecord> findByPlot_IdOrderByIrrigationDateDesc(Long plotId);

    List<IrrigationRecord> findAllByOrderByIrrigationDateDesc();

    List<IrrigationRecord> findByPlot_IdInOrderByIrrigationDateDesc(java.util.Collection<Long> plotIds);

    List<IrrigationRecord> findByPlot_User_IdOrderByIrrigationDateDesc(Long userId);

    // Ownership-scoped lookup: returns empty when the record's plot belongs to another user.
    Optional<IrrigationRecord> findByIdAndPlot_User_Id(Long id, Long userId);

    long countByPlot_Id(Long plotId);

    long countByPlot_User_Id(Long userId);

    void deleteByPlot_Id(Long plotId);

    @Query("""
                SELECT COALESCE(SUM(r.waterAmountLiters), 0)
                FROM IrrigationRecord r
            """)
    BigDecimal sumWaterConsumed();

    @Query("""
                SELECT COALESCE(SUM(r.waterAmountLiters), 0)
                FROM IrrigationRecord r
                WHERE r.plot.user.id = :userId
            """)
    BigDecimal sumWaterConsumedByUserId(@Param("userId") Long userId);

    @Query("""
                SELECT COUNT(DISTINCT r.plot.id)
                FROM IrrigationRecord r
            """)
    long countDistinctIrrigatedPlots();

    @Query("""
                SELECT COUNT(DISTINCT r.plot.id)
                FROM IrrigationRecord r
                WHERE r.plot.user.id = :userId
            """)
    long countDistinctIrrigatedPlotsByUserId(@Param("userId") Long userId);

    Optional<IrrigationRecord> findTopByOrderByIrrigationDateDesc();

    Optional<IrrigationRecord> findTopByPlot_User_IdOrderByIrrigationDateDesc(Long userId);

    @Query("""
                SELECT COALESCE(SUM(r.waterAmountLiters), 0)
                FROM IrrigationRecord r
                WHERE r.plot.user.id = :userId
                  AND r.plot.waterSource = :source
                  AND r.irrigationDate >= :from
                  AND r.irrigationDate < :to
            """)
    BigDecimal sumWaterByUserSourceBetween(@Param("userId") Long userId,
                                           @Param("source") String source,
                                           @Param("from") Instant from,
                                           @Param("to") Instant to);
}
