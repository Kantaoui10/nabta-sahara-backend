package ma.nabta.sahara.entity;

import jakarta.persistence.*;

import java.time.LocalDate;

@Entity
@Table(name = "plots")
public class Plot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 100)
    private String region;

    @Column(nullable = false, length = 50)
    private String crop;

    @Column(name = "area_m2", nullable = false)
    private Double areaM2;

    @Column(name = "temperature_c", nullable = false)
    private Double temperatureC;

    @Column(nullable = false, length = 50)
    private String soil;

    @Column(nullable = false, length = 50)
    private String irrigation;

    @Column(name = "growth_stage", nullable = false, length = 80)
    private String growthStage = "UNSPECIFIED";

    /** Optional: lets the app derive the growth stage and plan irrigation. Nullable for existing rows. */
    @Column(name = "planting_date")
    private LocalDate plantingDate;

    /** WELL | NETWORK | DAM | OTHER (free text kept short); null when unknown. */
    @Column(name = "water_source", length = 30)
    private String waterSource;

    /** Total delivery rate of the plot's irrigation system in litres per hour; null when unknown. */
    /** Optional: field boundary drawn on the map, as a JSON array of [lat, lng] pairs. */
    @Column(name = "boundary", columnDefinition = "TEXT")
    private String boundary;

    @Column(name = "flow_rate_lph")
    private Double flowRateLph;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    public Plot() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public String getCrop() {
        return crop;
    }

    public void setCrop(String crop) {
        this.crop = crop;
    }

    public Double getAreaM2() {
        return areaM2;
    }

    public void setAreaM2(Double areaM2) {
        this.areaM2 = areaM2;
    }

    public Double getTemperatureC() {
        return temperatureC;
    }

    public void setTemperatureC(Double temperatureC) {
        this.temperatureC = temperatureC;
    }

    public String getSoil() {
        return soil;
    }

    public void setSoil(String soil) {
        this.soil = soil;
    }

    public String getIrrigation() {
        return irrigation;
    }

    public void setIrrigation(String irrigation) {
        this.irrigation = irrigation;
    }

    public String getGrowthStage() {
        return growthStage;
    }

    public void setGrowthStage(String growthStage) {
        this.growthStage = growthStage;
    }

    public LocalDate getPlantingDate() {
        return plantingDate;
    }

    public void setPlantingDate(LocalDate plantingDate) {
        this.plantingDate = plantingDate;
    }

    public String getWaterSource() {
        return waterSource;
    }

    public void setWaterSource(String waterSource) {
        this.waterSource = waterSource;
    }

    public String getBoundary() {
        return boundary;
    }

    public void setBoundary(String boundary) {
        this.boundary = boundary;
    }

    public Double getFlowRateLph() {
        return flowRateLph;
    }

    public void setFlowRateLph(Double flowRateLph) {
        this.flowRateLph = flowRateLph;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }
}
