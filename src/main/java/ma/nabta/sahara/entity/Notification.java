package ma.nabta.sahara.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * In-app notification shown by the bell in the top bar.
 * Texts are not stored: only i18n keys + the plot name, so the client renders them in the user's language.
 */
@Entity
@Table(name = "notifications", indexes = {
        @Index(name = "idx_notification_user_created", columnList = "user_id, created_at")
})
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** RECOMMENDATION | IRRIGATION | WEATHER | SYSTEM */
    @Column(nullable = false, length = 30)
    private String type;

    /** HIGH | MEDIUM | LOW (drives the badge tone) */
    @Column(nullable = false, length = 20)
    private String severity = "LOW";

    @Column(name = "title_key", nullable = false, length = 255)
    private String titleKey;

    @Column(name = "body_key", length = 255)
    private String bodyKey;

    @Column(name = "plot_name", length = 150)
    private String plotName;

    /** Optional amount (litres) used by IRRIGATION notifications. */
    @Column(name = "amount_liters")
    private Double amountLiters;

    @Column(name = "reference_id")
    private Long referenceId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "read_at")
    private Instant readAt;

    public Notification() {
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getTitleKey() { return titleKey; }
    public void setTitleKey(String titleKey) { this.titleKey = titleKey; }
    public String getBodyKey() { return bodyKey; }
    public void setBodyKey(String bodyKey) { this.bodyKey = bodyKey; }
    public String getPlotName() { return plotName; }
    public void setPlotName(String plotName) { this.plotName = plotName; }
    public Double getAmountLiters() { return amountLiters; }
    public void setAmountLiters(Double amountLiters) { this.amountLiters = amountLiters; }
    public Long getReferenceId() { return referenceId; }
    public void setReferenceId(Long referenceId) { this.referenceId = referenceId; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getReadAt() { return readAt; }
    public void setReadAt(Instant readAt) { this.readAt = readAt; }
}
