package ma.nabta.sahara.service;

import ma.nabta.sahara.entity.Plot;
import ma.nabta.sahara.entity.PlotMember;
import ma.nabta.sahara.exception.ResourceNotFoundException;
import ma.nabta.sahara.repository.PlotMemberRepository;
import ma.nabta.sahara.repository.PlotRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Single place that answers "what may this user do with this plot".
 * A plot the user cannot see is reported as "not found" (404), so its existence is never disclosed.
 */
@Service
@Transactional(readOnly = true)
public class AccessService {

    private final PlotRepository plots;
    private final PlotMemberRepository members;

    public AccessService(PlotRepository plots, PlotMemberRepository members) {
        this.plots = plots;
        this.members = members;
    }

    /** OWNER, WORKER, TECHNICIAN or NONE. */
    public String levelOf(Plot plot, Long userId) {
        if (plot.getUser() != null && userId.equals(plot.getUser().getId())) return PlotAccess.OWNER;
        return members.findByPlot_IdAndUserId(plot.getId(), userId)
                .map(m -> PlotAccess.normalizeMemberRole(m.getRole()))
                .orElse(PlotAccess.NONE);
    }

    public Plot requireView(Long plotId, Long userId) {
        Plot plot = plots.findById(plotId).orElseThrow(() -> notFound(plotId));
        if (!PlotAccess.canView(levelOf(plot, userId))) throw notFound(plotId);
        return plot;
    }

    /** Owner only. */
    public Plot requireEdit(Long plotId, Long userId) {
        Plot plot = plots.findById(plotId).orElseThrow(() -> notFound(plotId));
        if (!PlotAccess.canEdit(levelOf(plot, userId))) throw notFound(plotId);
        return plot;
    }

    public Plot requireLogIrrigation(Long plotId, Long userId) {
        Plot plot = plots.findById(plotId).orElseThrow(() -> notFound(plotId));
        if (!PlotAccess.canLogIrrigation(levelOf(plot, userId))) throw notFound(plotId);
        return plot;
    }

    public Optional<Plot> findViewable(Long plotId, Long userId) {
        return plots.findById(plotId).filter(p -> PlotAccess.canView(levelOf(p, userId)));
    }

    /** Plots the user owns plus the plots shared with them, without duplicates, owned first. */
    public List<Plot> viewablePlots(Long userId) {
        Map<Long, Plot> out = new LinkedHashMap<>();
        for (Plot p : plots.findByUser_Id(userId)) out.put(p.getId(), p);
        for (PlotMember m : members.findByUserId(userId)) {
            if (PlotAccess.canView(PlotAccess.normalizeMemberRole(m.getRole()))) {
                out.putIfAbsent(m.getPlot().getId(), m.getPlot());
            }
        }
        return new ArrayList<>(out.values());
    }

    public List<Long> viewablePlotIds(Long userId) {
        return viewablePlots(userId).stream().map(Plot::getId).toList();
    }

    private static ResourceNotFoundException notFound(Long plotId) {
        return new ResourceNotFoundException("Plot not found with ID: " + plotId);
    }
}
