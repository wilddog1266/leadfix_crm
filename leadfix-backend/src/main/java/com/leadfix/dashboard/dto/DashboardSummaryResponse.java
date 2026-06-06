package com.leadfix.dashboard.dto;

import java.math.BigDecimal;

public record DashboardSummaryResponse(
        long newLeads,
        long receivedLeads,
        long diagnosisLeads,
        long inProgressLeads,
        long waitingPartsLeads,
        long readyLeads,
        long completedLeads,
        long cancelledLeads,
        long overdueReminders,
        long dueTodayReminders,
        long totalClients,
        BigDecimal estimatedRevenue,
        BigDecimal completedRevenue
) {
}
