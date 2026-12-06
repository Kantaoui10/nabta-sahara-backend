package ma.nabta.sahara.service;

import ma.nabta.sahara.dto.water.WaterQuotaRequest;
import ma.nabta.sahara.dto.water.WaterQuotaResponse;
import ma.nabta.sahara.entity.WaterQuota;
import ma.nabta.sahara.exception.ResourceNotFoundException;
import ma.nabta.sahara.repository.IrrigationRecordRepository;
import ma.nabta.sahara.repository.PlotRepository;
import ma.nabta.sahara.repository.WaterQuotaRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class WaterQuotaService {

    static final Set<String> SOURCES = Set.of("WELL", "NETWORK", "DAM", "OTHER");
    static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");

    private final WaterQuotaRepository quotas;
    private final IrrigationRecordRepository records;
    private final PlotRepository plots;
    private final NotificationService notifications;
    private final Clock clock;

    @Autowired
    public WaterQuotaService(WaterQuotaRepository quotas, IrrigationRecordRepository records, PlotRepository plots,
                             NotificationService notifications) {
        this(quotas, records, plots, notifications, Clock.system(ZONE));
    }

    WaterQuotaService(WaterQuotaRepository quotas, IrrigationRecordRepository records, PlotRepository plots,
                      NotificationService notifications, Clock clock) {
        this.quotas = quotas;
        this.records = records;
        this.plots = plots;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<WaterQuotaResponse> list(Long userId) {
        return quotas.findByUserIdOrderBySourceTypeAsc(userId).stream().map(q -> toResponse(q, userId)).toList();
    }

    @Transactional
    public WaterQuotaResponse upsert(Long userId, WaterQuotaRequest req) {
        String type = normalize(req.sourceType());
        WaterQuota q = quotas.findByUserIdAndSourceType(userId, type).orElseGet(WaterQuota::new);
        q.setUserId(userId);
        q.setSourceType(type);
        q.setMonthlyQuotaM3(req.monthlyQuotaM3());
        return toResponse(quotas.save(q), userId);
    }

    @Transactional
    public void delete(Long userId, String sourceType) {
        WaterQuota q = quotas.findByUserIdAndSourceType(userId, normalize(sourceType))
                .orElseThrow(() -> new ResourceNotFoundException("Quota not found"));
        quotas.delete(q);
    }

    /** "OVER" when the month's logged use reached the allowance, "WARN" from 85%, otherwise null. */
    static String alertLevel(double usedLiters, double monthlyQuotaM3) {
        double quotaL = monthlyQuotaM3 * 1000;
        if (quotaL <= 0) return null;
        if (usedLiters >= quotaL) return "OVER";
        return usedLiters >= quotaL * 0.85 ? "WARN" : null;
    }

    /**
     * Called after an irrigation is logged: notifies once per month and level when the logged use of the
     * plot's water source reaches 85% or 100% of the allowance. Does nothing without an allowance.
     */
    @Transactional
    public void checkAfterRecord(Long userId, String waterSource) {
        if (waterSource == null) return;
        quotas.findByUserIdAndSourceType(userId, waterSource).ifPresent(q -> {
            LocalDate first = LocalDate.now(clock).withDayOfMonth(1);
            Instant from = first.atStartOfDay(ZONE).toInstant();
            Instant to = first.plusMonths(1).atStartOfDay(ZONE).toInstant();
            double used = records.sumWaterByUserSourceBetween(userId, waterSource, from, to).doubleValue();
            String level = alertLevel(used, q.getMonthlyQuotaM3());
            if (level == null) return;
            boolean over = "OVER".equals(level);
            notifications.notifyUserOnce(userId, "IRRIGATION", over ? "HIGH" : "MEDIUM",
                    over ? "NOTIFICATIONS.QUOTA_OVER" : "NOTIFICATIONS.QUOTA_WARN", "NOTIFICATIONS.QUOTA_BODY",
                    waterSource, used, null, from);
        });
    }

    private WaterQuotaResponse toResponse(WaterQuota q, Long userId) {
        LocalDate today = LocalDate.now(clock);
        LocalDate first = today.withDayOfMonth(1);
        Instant from = first.atStartOfDay(ZONE).toInstant();
        Instant to = first.plusMonths(1).atStartOfDay(ZONE).toInstant();
        double used = records.sumWaterByUserSourceBetween(userId, q.getSourceType(), from, to).doubleValue();
        int count = (int) plots.findByUser_Id(userId).stream()
                .filter(p -> q.getSourceType().equals(p.getWaterSource()))
                .count();
        return new WaterQuotaResponse(q.getSourceType(), q.getMonthlyQuotaM3(), used, count,
                today.lengthOfMonth(), today.getDayOfMonth());
    }

    private static String normalize(String s) {
        String t = s == null ? "" : s.trim().toUpperCase(Locale.ROOT);
        if (!SOURCES.contains(t)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown water source");
        return t;
    }
}
