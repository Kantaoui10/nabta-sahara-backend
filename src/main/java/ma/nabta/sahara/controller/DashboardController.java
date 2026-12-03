package ma.nabta.sahara.controller;

import ma.nabta.sahara.dto.dashboard.DashboardSummaryResponse;
import ma.nabta.sahara.service.AuthService;
import ma.nabta.sahara.service.DashboardService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;
    private final AuthService authService;

    public DashboardController(DashboardService dashboardService, AuthService authService) {
        this.dashboardService = dashboardService;
        this.authService = authService;
    }

    @GetMapping("/summary")
    public DashboardSummaryResponse getSummary(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        Long resolvedId = authService.resolveAuthenticatedUserId(authHeader, userId);
        return dashboardService.getSummary(resolvedId);
    }
}
