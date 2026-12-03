
package ma.nabta.sahara.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "recommendations", uniqueConstraints = {
        @UniqueConstraint(name = "uk_recommendation_deduplication_key", columnNames = "deduplication_key")
}, indexes = {
        @Index(name = "idx_recommendation_plot", columnList = "plot_id"),
        @Index(name = "idx_recommendation_status", columnList = "status")
})
public class Recommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plot_id", nullable = false)
    private Plot plot;

    @Column(name = "deduplication_key", nullable = false, unique = true, length = 180)
    private String deduplicationKey;

    @Column(name = "recommendation_type", nullable = false, length = 30)
    private String type;

    @Column(nullable = false, length = 20)
    private String priority;

    @Column(nullable = false, length = 20)
    private String status = "PENDING";

    @Column(name = "title_key", nullable = false, length = 255)
    private String titleKey;

    @Column(name = "description_key", nullable = false, length = 255)
    private String descriptionKey;

    @Column(name = "action_key", nullable = false, length = 255)
    private String actionKey;

    @Column(name = "city_id", length = 100)
    private String cityId;

    @Column(name = "city_name_key", length = 150)
    private String cityNameKey;

    @Column(length = 100)
    private String crop;

    @Column(name = "growth_stage", length = 80)
    private String growthStage;

    @Column(length = 100)
    private String region;

    @Column(name = "temperature_c", precision = 6, scale = 2)
    private BigDecimal temperatureC;

    @Column(name = "humidity_percent", precision = 6, scale = 2)
    private BigDecimal humidityPercent;

    @Column(name = "wind_speed_kmh", precision = 6, scale = 2)
    private BigDecimal windSpeedKmh;

    @Column(name = "rain_probability", precision = 6, scale = 2)
    private BigDecimal rainProbability;

    @Column(name = "evaporation_mm", precision = 8, scale = 2)
    private BigDecimal evaporationMm;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Plot getPlot() {
        return plot;
    }

    public void setPlot(Plot plot) {
        this.plot = plot;
    }

    public String getDeduplicationKey() {
        return deduplicationKey;
    }

    public void setDeduplicationKey(String deduplicationKey) {
        this.deduplicationKey = deduplicationKey;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getTitleKey() {
        return titleKey;
    }

    public void setTitleKey(String titleKey) {
        this.titleKey = titleKey;
    }

    public String getDescriptionKey() {
        return descriptionKey;
    }

    public void setDescriptionKey(String descriptionKey) {
        this.descriptionKey = descriptionKey;
    }

    public String getActionKey() {
        return actionKey;
    }

    public void setActionKey(String actionKey) {
        this.actionKey = actionKey;
    }

    public String getCityId() {
        return cityId;
    }

    public void setCityId(String cityId) {
        this.cityId = cityId;
    }

    public String getCityNameKey() {
        return cityNameKey;
    }

    public void setCityNameKey(String cityNameKey) {
        this.cityNameKey = cityNameKey;
    }

    public String getCrop() {
        return crop;
    }

    public void setCrop(String crop) {
        this.crop = crop;
    }

    public String getGrowthStage() {
        return growthStage;
    }

    public void setGrowthStage(String growthStage) {
        this.growthStage = growthStage;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public BigDecimal getTemperatureC() {
        return temperatureC;
    }

    public void setTemperatureC(BigDecimal temperatureC) {
        this.temperatureC = temperatureC;
    }

    public BigDecimal getHumidityPercent() {
        return humidityPercent;
    }

    public void setHumidityPercent(BigDecimal humidityPercent) {
        this.humidityPercent = humidityPercent;
    }

    public BigDecimal getWindSpeedKmh() {
        return windSpeedKmh;
    }

    public void setWindSpeedKmh(BigDecimal windSpeedKmh) {
        this.windSpeedKmh = windSpeedKmh;
    }

    public BigDecimal getRainProbability() {
        return rainProbability;
    }

    public void setRainProbability(BigDecimal rainProbability) {
        this.rainProbability = rainProbability;
    }

    public BigDecimal getEvaporationMm() {
        return evaporationMm;
    }

    public void setEvaporationMm(BigDecimal evaporationMm) {
        this.evaporationMm = evaporationMm;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
