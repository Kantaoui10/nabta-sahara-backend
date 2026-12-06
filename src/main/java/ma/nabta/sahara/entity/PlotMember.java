package ma.nabta.sahara.entity;

import jakarta.persistence.*;

import java.time.Instant;

/** Gives a non-owner access to a plot. The owner is Plot.user and is not stored here. */
@Entity
@Table(name = "plot_members",
        uniqueConstraints = @UniqueConstraint(name = "uk_plot_member", columnNames = {"plot_id", "user_id"}))
public class PlotMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plot_id", nullable = false)
    private Plot plot;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** WORKER | TECHNICIAN (see PlotAccess). */
    @Column(nullable = false, length = 20)
    private String role;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Plot getPlot() { return plot; }
    public void setPlot(Plot plot) { this.plot = plot; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public Instant getCreatedAt() { return createdAt; }
}
