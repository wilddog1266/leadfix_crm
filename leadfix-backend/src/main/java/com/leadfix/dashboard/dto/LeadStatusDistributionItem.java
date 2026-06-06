package com.leadfix.dashboard.dto;

import com.leadfix.lead.entity.LeadStatus;

public record LeadStatusDistributionItem(
        LeadStatus status,
        long count
) {
}
