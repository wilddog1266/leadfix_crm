package com.leadfix.repair.controller;

import com.leadfix.common.response.ApiResponse;
import com.leadfix.common.security.SecurityUtils;
import com.leadfix.repair.dto.RepairEventRequest;
import com.leadfix.repair.dto.RepairEventResponse;
import com.leadfix.repair.dto.RepairEventUpdateRequest;
import com.leadfix.repair.service.RepairEventService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/leads/{leadId}/timeline")
public class RepairEventController {

    private final RepairEventService repairEventService;

    public RepairEventController(RepairEventService repairEventService) {
        this.repairEventService = repairEventService;
    }

    @GetMapping
    public ApiResponse<List<RepairEventResponse>> list(@PathVariable Long leadId) {
        return ApiResponse.ok(repairEventService.list(SecurityUtils.currentUser(), leadId));
    }

    @PostMapping
    public ApiResponse<RepairEventResponse> create(@PathVariable Long leadId, @Valid @RequestBody RepairEventRequest request) {
        return ApiResponse.ok(repairEventService.create(SecurityUtils.currentUser(), leadId, request), "Repair event added");
    }

    @PutMapping("/{eventId}")
    public ApiResponse<RepairEventResponse> update(
            @PathVariable Long leadId,
            @PathVariable Long eventId,
            @Valid @RequestBody RepairEventUpdateRequest request
    ) {
        return ApiResponse.ok(repairEventService.update(SecurityUtils.currentUser(), leadId, eventId, request), "Repair event updated");
    }

    @DeleteMapping("/{eventId}")
    public ApiResponse<Void> delete(@PathVariable Long leadId, @PathVariable Long eventId) {
        repairEventService.delete(SecurityUtils.currentUser(), leadId, eventId);
        return ApiResponse.ok(null, "Repair event deleted");
    }
}
