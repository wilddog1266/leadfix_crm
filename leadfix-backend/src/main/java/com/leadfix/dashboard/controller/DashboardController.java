package com.leadfix.dashboard.controller;

import com.leadfix.activity.dto.ActivityResponse;
import com.leadfix.common.response.ApiResponse;
import com.leadfix.common.response.PageResponse;
import com.leadfix.common.security.SecurityUtils;
import com.leadfix.dashboard.dto.DashboardSummaryResponse;
import com.leadfix.dashboard.dto.LeadStatusDistributionItem;
import com.leadfix.dashboard.service.DashboardService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    public ApiResponse<DashboardSummaryResponse> summary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ApiResponse.ok(dashboardService.summary(SecurityUtils.currentUser(), from, to));
    }

    @GetMapping("/lead-statuses")
    public ApiResponse<List<LeadStatusDistributionItem>> leadStatuses(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ApiResponse.ok(dashboardService.leadStatuses(SecurityUtils.currentUser(), from, to));
    }

    @GetMapping("/recent-activities")
    public ApiResponse<PageResponse<ActivityResponse>> recentActivities(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ApiResponse.ok(dashboardService.recentActivities(SecurityUtils.currentUser(), page, size));
    }
}
