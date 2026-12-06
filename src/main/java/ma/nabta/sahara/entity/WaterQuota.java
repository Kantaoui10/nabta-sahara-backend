package ma.nabta.sahara.entity;

import jakarta.persistence.*;

import java.time.Instant;

/** Monthly water allowance (m³) a user has for one water source (well, network, dam...). */
@Entity
@Table(name = "water_quotas",
        uniqueConstraints = @UniqueConstraint(name = "uk_water_quota_user_source", columnNames = {"user_id", "source_type"}))
public class WaterQuota {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** Same codes as Plot.waterSource: WELL, NETWORK, DAM, OTHER. */
    @Column(name = "source_type", nullable = false, length = 30)
    private String sourceType;

    @Column(name = "monthly_quota_m3", nullable = false)
    private Double monthlyQuotaM3;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Double getMonthlyQuotaM3() { return monthlyQuotaM3; }
    public void setMonthlyQuotaM3(Double monthlyQuotaM3) { this.monthlyQuotaM3 = monthlyQuotaM3; }
    public Instant getUpdatedAt() { return updatedAt; }
}
