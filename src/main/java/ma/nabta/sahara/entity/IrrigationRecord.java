
package ma.nabta.sahara.entity;

import jakarta.persistence.*;
import ma.nabta.sahara.enums.IrrigationRecordSource;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "irrigation_records")
public class IrrigationRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plot_id", nullable = false)
    private Plot plot;

    @Column(name = "irrigation_date", nullable = false)
    private Instant irrigationDate;

    @Column(name = "duration_minutes", nullable = false)
    private Integer durationMinutes;

    @Column(name = "water_amount_liters", nullable = false, precision = 12, scale = 2)
    private BigDecimal waterAmountLiters;

    @Column(name = "irrigation_method", nullable = false, length = 50)
    private String irrigationMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private IrrigationRecordSource source;

    @Column(name = "recommendation_id", length = 100)
    private String recommendationId;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public IrrigationRecord() {
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Plot getPlot() {
        return plot;
    }

    public void setPlot(Plot plot) {
        this.plot = plot;
    }

    public Instant getIrrigationDate() {
        return irrigationDate;
    }

    public void setIrrigationDate(Instant irrigationDate) {
        this.irrigationDate = irrigationDate;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(Integer durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public BigDecimal getWaterAmountLiters() {
        return waterAmountLiters;
    }

    public void setWaterAmountLiters(BigDecimal waterAmountLiters) {
        this.waterAmountLiters = waterAmountLiters;
    }

    public String getIrrigationMethod() {
        return irrigationMethod;
    }

    public void setIrrigationMethod(String irrigationMethod) {
        this.irrigationMethod = irrigationMethod;
    }

    public IrrigationRecordSource getSource() {
        return source;
    }

    public void setSource(IrrigationRecordSource source) {
        this.source = source;
    }

    public String getRecommendationId() {
        return recommendationId;
    }

    public void setRecommendationId(String recommendationId) {
        this.recommendationId = recommendationId;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
