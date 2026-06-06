package com.leadfix.reporting;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leadfixexports;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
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
class ExportIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void leadsExportRespectsTenantFiltersAndEscapesCsv() throws Exception {
        String firstToken = register("export-leads-a@example.com");
        String secondToken = register("export-leads-b@example.com");
        long matchingLeadId = createLead(firstToken, "Alice, \"VIP\"", "+15558000001", "Website", "125.00", null);
        createLead(firstToken, "Referral Customer", "+15558000002", "Referral", "225.00", null);
        createLead(secondToken, "Foreign Customer", "+15558000003", "Website", "325.00", null);
        updateLeadStatus(firstToken, matchingLeadId, "COMPLETED");

        String csv = mockMvc.perform(get("/api/leads/export")
                        .header("Authorization", "Bearer " + firstToken)
                        .param("source", "Website")
                        .param("status", "COMPLETED"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("leadfix-leads.csv")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(csv).contains("Lead ID,Customer Name,Customer Phone,Device Type,Device Model,Status,Source,Estimated Price,Final Price,Effective Price,Assigned Employee,Created At,Updated At");
        assertThat(csv).contains("\"Alice, \"\"VIP\"\"\"");
        assertThat(csv).contains("COMPLETED");
        assertThat(csv).contains("125");
        assertThat(csv).doesNotContain("Referral Customer");
        assertThat(csv).doesNotContain("Foreign Customer");
    }

    @Test
    void clientsExportRespectsTenantSearchAndHeaders() throws Exception {
        String firstToken = register("export-clients-a@example.com");
        String secondToken = register("export-clients-b@example.com");
        createClient(firstToken, "Bob, \"Repair\"", "+15558000004", "Walk-in");
        createClient(firstToken, "Charlie Customer", "+15558000005", "Referral");
        createClient(secondToken, "Foreign Client", "+15558000006", "Walk-in");

        String csv = mockMvc.perform(get("/api/clients/export")
                        .header("Authorization", "Bearer " + firstToken)
                        .param("search", "Bob"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("leadfix-clients.csv")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(csv).contains("Client ID,Full Name,Phone,Email,Source,Created At");
        assertThat(csv).contains("\"Bob, \"\"Repair\"\"\"");
        assertThat(csv).doesNotContain("Charlie Customer");
        assertThat(csv).doesNotContain("Foreign Client");
    }

    @Test
    void remindersExportRespectsFiltersAndTenantIsolation() throws Exception {
        String firstToken = register("export-reminders-a@example.com");
        String secondToken = register("export-reminders-b@example.com");
        long firstLeadId = createLead(firstToken, "Open Reminder Lead", "+15558000007", "Website", null, null);
        long secondLeadId = createLead(firstToken, "Completed Reminder Lead", "+15558000008", "Website", null, null);
        long foreignLeadId = createLead(secondToken, "Foreign Reminder Lead", "+15558000009", "Website", null, null);
        createReminder(firstToken, firstLeadId, "Call customer", Instant.parse("2030-01-01T10:00:00Z"));
        long completedReminderId = createReminder(firstToken, secondLeadId, "Completed reminder", Instant.parse("2030-01-02T10:00:00Z"));
        createReminder(secondToken, foreignLeadId, "Foreign reminder", Instant.parse("2030-01-03T10:00:00Z"));
        updateReminderStatus(firstToken, completedReminderId, "COMPLETED");

        String csv = mockMvc.perform(get("/api/reminders/export")
                        .header("Authorization", "Bearer " + firstToken)
                        .param("status", "OPEN")
                        .param("leadId", String.valueOf(firstLeadId)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("leadfix-reminders.csv")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(csv).contains("Reminder ID,Title,Status,Due At,Assigned Employee,Lead,Client,Created At");
        assertThat(csv).contains("Call customer");
        assertThat(csv).doesNotContain("Completed reminder");
        assertThat(csv).doesNotContain("Foreign reminder");
    }

    @Test
    void technicianCannotExportReports() throws Exception {
        String ownerToken = register("export-technician-owner@example.com");
        createUser(ownerToken, "Export Tech", "export-tech@example.com", "TECHNICIAN");
        String technicianToken = login("export-tech@example.com");

        mockMvc.perform(get("/api/leads/export")
                        .header("Authorization", "Bearer " + technicianToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    private String register(String email) throws Exception {
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyName": "Export Test Company",
                                  "fullName": "Export Owner",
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

    private String login(String email) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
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

    private void createUser(String token, String fullName, String email, String role) throws Exception {
        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "%s",
                                  "email": "%s",
                                  "password": "StrongPassword123",
                                  "role": "%s"
                                }
                                """.formatted(fullName, email, role)))
                .andExpect(status().isOk());
    }

    private long createLead(String token, String customerName, String customerPhone, String source, String estimatedPrice, String finalPrice) throws Exception {
        String body = mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clientId": null,
                                  "assignedToUserId": null,
                                  "customerName": %s,
                                  "customerPhone": "%s",
                                  "deviceType": "Phone",
                                  "deviceModel": "iPhone 13",
                                  "problemDescription": "Repair request",
                                  "source": "%s",
                                  "estimatedPrice": %s,
                                  "finalPrice": %s
                                }
                                """.formatted(jsonString(customerName), customerPhone, source, jsonNumber(estimatedPrice), jsonNumber(finalPrice))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(body).get("data").get("id").asLong();
    }

    private void updateLeadStatus(String token, long leadId, String status) throws Exception {
        mockMvc.perform(patch("/api/leads/{id}/status", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "%s"
                                }
                                """.formatted(status)))
                .andExpect(status().isOk());
    }

    private void createClient(String token, String fullName, String phone, String source) throws Exception {
        mockMvc.perform(post("/api/clients")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": %s,
                                  "phone": "%s",
                                  "email": null,
                                  "source": "%s",
                                  "notes": null
                                }
                                """.formatted(jsonString(fullName), phone, source)))
                .andExpect(status().isOk());
    }

    private long createReminder(String token, long leadId, String title, Instant dueAt) throws Exception {
        String body = mockMvc.perform(post("/api/reminders")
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
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(body).get("data").get("id").asLong();
    }

    private void updateReminderStatus(String token, long reminderId, String status) throws Exception {
        mockMvc.perform(patch("/api/reminders/{id}/status", reminderId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "%s"
                                }
                                """.formatted(status)))
                .andExpect(status().isOk());
    }

    private String jsonString(String value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private String jsonNumber(String value) {
        return value == null ? "null" : value;
    }
}
