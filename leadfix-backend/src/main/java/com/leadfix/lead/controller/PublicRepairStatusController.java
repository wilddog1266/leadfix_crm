package com.leadfix.lead.controller;

import com.leadfix.common.response.ApiResponse;
import com.leadfix.lead.dto.PublicRepairStatusResponse;
import com.leadfix.lead.service.LeadService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/repair-status")
public class PublicRepairStatusController {

    private final LeadService leadService;

    public PublicRepairStatusController(LeadService leadService) {
        this.leadService = leadService;
    }

    @GetMapping("/{token}")
    public ApiResponse<PublicRepairStatusResponse> get(@PathVariable String token) {
        return ApiResponse.ok(leadService.getPublicRepairStatus(token));
    }
}
