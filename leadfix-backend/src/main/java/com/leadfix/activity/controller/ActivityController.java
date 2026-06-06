package com.leadfix.activity.controller;

import com.leadfix.activity.dto.ActivityResponse;
import com.leadfix.activity.entity.ActivityType;
import com.leadfix.activity.service.ActivityService;
import com.leadfix.common.response.ApiResponse;
import com.leadfix.common.response.PageResponse;
import com.leadfix.common.security.SecurityUtils;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ActivityController {

    private final ActivityService activityService;

    public ActivityController(ActivityService activityService) {
        this.activityService = activityService;
    }

    @GetMapping("/api/leads/{leadId}/activities")
    public ApiResponse<PageResponse<ActivityResponse>> leadActivities(
            @PathVariable Long leadId,
            @RequestParam(required = false) ActivityType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort
    ) {
        return ApiResponse.ok(activityService.listForLead(SecurityUtils.currentUser(), leadId, type, page, size, sort));
    }

    @GetMapping("/api/activities")
    public ApiResponse<PageResponse<ActivityResponse>> activities(
            @RequestParam(required = false) Long leadId,
            @RequestParam(required = false) Long clientId,
            @RequestParam(required = false) Long actorUserId,
            @RequestParam(required = false) ActivityType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant createdFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant createdTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort
    ) {
        return ApiResponse.ok(activityService.list(
                SecurityUtils.currentUser(),
                leadId,
                clientId,
                actorUserId,
                type,
                createdFrom,
                createdTo,
                page,
                size,
                sort
        ));
    }
}
