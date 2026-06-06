package com.leadfix.dashboard;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leadfixdashboard;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "leadfix.jwt.secret=test-secret-with-at-least-32-characters",
        "leadfix.jwt.issuer=leadfix-test",
        "leadfix.jwt.access-token-ttl-minutes=20",
        "leadfix.jwt.refresh-token-ttl-days=14",
        "app.rate-limit.enabled=false"
})
@AutoConfigureMockMvc
class DashboardIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void dashboardRequiresAuth() throws Exception {
        mockMvc.perform(get("/api/dashboard/summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void summaryReturnsOnlyCurrentCompanyMetrics() throws Exception {
        String firstToken = register("dashboard-tenant-a@example.com");
        String secondToken = register("dashboard-tenant-b@example.com");
        createClient(firstToken, "Tenant A Client", "+15554000001");
        createClient(secondToken, "Tenant B Client", "+15554000002");
        createLead(firstToken, "Tenant A Lead", "+15554000003", "100.00", null);
        createLead(secondToken, "Tenant B Lead", "+15554000004", "200.00", null);

        mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", "Bearer " + firstToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.newLeads").value(1))
                .andExpect(jsonPath("$.data.totalClients").value(1))
                .andExpect(jsonPath("$.data.estimatedRevenue").value(100.00));
    }

    @Test
    void summaryCountsLeadStatusesCorrectly() throws Exception {
        String token = register("dashboard-statuses@example.com");
        long inProgressLead = createLead(token, "In Progress", "+15554000005", "10.00", null);
        long waitingPartsLead = createLead(token, "Waiting Parts", "+15554000006", "20.00", null);
        long readyLead = createLead(token, "Ready", "+15554000007", "30.00", null);
        long completedLead = createLead(token, "Completed", "+15554000008", "40.00", "50.00");
        long cancelledLead = createLead(token, "Cancelled", "+15554000009", "60.00", null);
        createLead(token, "New", "+15554000010", "70.00", null);

        updateLeadStatus(token, inProgressLead, "IN_PROGRESS");
        updateLeadStatus(token, waitingPartsLead, "WAITING_PARTS");
        updateLeadStatus(token, readyLead, "READY");
        updateLeadStatus(token, completedLead, "COMPLETED");
        updateLeadStatus(token, cancelledLead, "CANCELLED");

        mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.newLeads").value(1))
                .andExpect(jsonPath("$.data.inProgressLeads").value(1))
                .andExpect(jsonPath("$.data.waitingPartsLeads").value(1))
                .andExpect(jsonPath("$.data.readyLeads").value(1))
                .andExpect(jsonPath("$.data.completedLeads").value(1))
                .andExpect(jsonPath("$.data.cancelledLeads").value(1));
    }

    @Test
    void summaryCountsOverdueAndDueTodayRemindersCorrectly() throws Exception {
        String token = register("dashboard-reminders@example.com");
        long leadId = createLead(token, "Reminder Metrics", "+15554000011", "10.00", null);
        createReminder(token, leadId, "Overdue", Instant.now().minus(1, ChronoUnit.DAYS));
        createReminder(token, leadId, "Today", LocalDate.now(ZoneOffset.UTC).atTime(23, 59).toInstant(ZoneOffset.UTC));
        createReminder(token, leadId, "Future", Instant.now().plus(2, ChronoUnit.DAYS));

        mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overdueReminders").value(1))
                .andExpect(jsonPath("$.data.dueTodayReminders").value(1));
    }

    @Test
    void summarySumsRevenueCorrectly() throws Exception {
        String token = register("dashboard-revenue@example.com");
        long completedLead = createLead(token, "Completed Revenue", "+15554000012", "100.00", "150.00");
        long cancelledLead = createLead(token, "Cancelled Revenue", "+15554000013", "200.00", "300.00");
        createLead(token, "Open Revenue", "+15554000014", "50.00", null);
        updateLeadStatus(token, completedLead, "COMPLETED");
        updateLeadStatus(token, cancelledLead, "CANCELLED");

        mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.estimatedRevenue").value(150.00))
                .andExpect(jsonPath("$.data.completedRevenue").value(150.00));
    }

    @Test
    void completedRevenueFallsBackToEstimatedPriceWhenFinalPriceIsMissing() throws Exception {
        String token = register("dashboard-effective-revenue@example.com");
        long estimatedOnlyLead = createLead(token, "Estimated Only Revenue", "+15554000021", "125.00", null);
        long finalLead = createLead(token, "Final Revenue", "+15554000022", "100.00", "140.00");
        createLead(token, "Open Estimated Revenue", "+15554000023", "75.00", null);
        updateLeadStatus(token, estimatedOnlyLead, "COMPLETED");
        updateLeadStatus(token, finalLead, "COMPLETED");

        mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.completedRevenue").value(265.00));
    }

    @Test
    void updatingFinalPriceDoesNotOverwriteEstimatedPrice() throws Exception {
        String token = register("dashboard-final-no-overwrite@example.com");
        long leadId = createLead(token, "No Overwrite Revenue", "+15554000024", "90.00", null);

        mockMvc.perform(put("/api/leads/{id}", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clientId": null,
                                  "assignedToUserId": null,
                                  "customerName": "No Overwrite Revenue",
                                  "customerPhone": "+15554000024",
                                  "deviceType": "Phone",
                                  "deviceModel": "Pixel 8",
                                  "problemDescription": "Repair request",
                                  "source": "Website",
                                  "estimatedPrice": 90.00,
                                  "finalPrice": 120.00
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.estimatedPrice").value(90.00))
                .andExpect(jsonPath("$.data.finalPrice").value(120.00));
    }

    @Test
    void leadStatusDistributionWorks() throws Exception {
        String token = register("dashboard-distribution@example.com");
        long readyLead = createLead(token, "Ready Distribution", "+15554000015", "10.00", null);
        createLead(token, "New Distribution", "+15554000016", "20.00", null);
        updateLeadStatus(token, readyLead, "READY");

        mockMvc.perform(get("/api/dashboard/lead-statuses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(8)))
                .andExpect(jsonPath("$.data[*].status", hasItem("NEW")))
                .andExpect(jsonPath("$.data[*].status", hasItem("READY")));
    }

    @Test
    void recentActivitiesReturnsOnlyCurrentCompanyData() throws Exception {
        String firstToken = register("dashboard-activities-a@example.com");
        String secondToken = register("dashboard-activities-b@example.com");
        createLead(firstToken, "Activity A", "+15554000017", "10.00", null);
        createLead(secondToken, "Activity B", "+15554000018", "20.00", null);

        mockMvc.perform(get("/api/dashboard/recent-activities")
                        .header("Authorization", "Bearer " + firstToken)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].type").value("LEAD_CREATED"));
    }

    @Test
    void dateRangeFilterWorks() throws Exception {
        String token = register("dashboard-date-range@example.com");
        createLead(token, "Today Range", "+15554000019", "10.00", null);

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate tomorrow = today.plusDays(1);

        mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", "Bearer " + token)
                        .param("from", today.toString())
                        .param("to", today.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.newLeads").value(greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", "Bearer " + token)
                        .param("from", tomorrow.toString())
                        .param("to", tomorrow.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.newLeads").value(0));
    }

    private long createLead(String token, String customerName, String customerPhone, String estimatedPrice, String finalPrice) throws Exception {
        String body = mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clientId": null,
                                  "assignedToUserId": null,
                                  "customerName": "%s",
                                  "customerPhone": "%s",
                                  "deviceType": "Phone",
                                  "deviceModel": null,
                                  "problemDescription": "Repair request",
                                  "source": "Website",
                                  "estimatedPrice": %s,
                                  "finalPrice": %s
                                }
                                """.formatted(customerName, customerPhone, estimatedPrice == null ? "null" : estimatedPrice, finalPrice == null ? "null" : finalPrice)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(body).get("data").get("id").asLong();
    }

    private long createClient(String token, String fullName, String phone) throws Exception {
        String body = mockMvc.perform(post("/api/clients")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "%s",
                                  "phone": "%s",
                                  "email": null,
                                  "source": "Website",
                                  "notes": null
                                }
                                """.formatted(fullName, phone)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(body).get("data").get("id").asLong();
    }

    private void createReminder(String token, long leadId, String title, Instant dueAt) throws Exception {
        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "leadId": %d,
                                  "clientId": null,
                                  "assignedToUserId": null,
                                  "title": "%s",
                                  "description": null,
                                  "dueAt": "%s"
                                }
                                """.formatted(leadId, title, dueAt)))
                .andExpect(status().isOk());
    }

    private void updateLeadStatus(String token, long leadId, String status) throws Exception {
        mockMvc.perform(patch("/api/leads/{leadId}/status", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "%s"
                                }
                                """.formatted(status)))
                .andExpect(status().isOk());
    }

    private String register(String email) throws Exception {
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyName": "Dashboard Test Company",
                                  "fullName": "Dashboard Owner",
                                  "email": "%s",
                                  "password": "StrongPassword123"
                                }
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(body).get("data").get("accessToken").asText();
    }
}
