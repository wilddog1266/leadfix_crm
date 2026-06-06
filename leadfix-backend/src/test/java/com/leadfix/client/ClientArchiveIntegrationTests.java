package com.leadfix.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leadfix.common.security.JwtService;
import com.leadfix.company.entity.Company;
import com.leadfix.company.repository.CompanyRepository;
import com.leadfix.client.entity.Client;
import com.leadfix.client.repository.ClientRepository;
import com.leadfix.lead.entity.Lead;
import com.leadfix.lead.repository.LeadRepository;
import com.leadfix.reminder.entity.Reminder;
import com.leadfix.reminder.entity.ReminderStatus;
import com.leadfix.reminder.repository.ReminderRepository;
import com.leadfix.user.entity.User;
import com.leadfix.user.entity.UserRole;
import com.leadfix.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leadfixarchive;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "leadfix.jwt.secret=test-secret-with-at-least-32-characters",
        "leadfix.jwt.issuer=leadfix-test",
        "leadfix.jwt.access-token-ttl-minutes=20",
        "leadfix.jwt.refresh-token-ttl-days=14",
        "app.rate-limit.enabled=false",
        "app.telegram.mini-app-url=https://t.me/test_leadfix_bot"
})
@AutoConfigureMockMvc
class ClientArchiveIntegrationTests {

    private static final AtomicLong COUNTER = new AtomicLong();

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired CompanyRepository companyRepository;
    @Autowired ClientRepository clientRepository;
    @Autowired LeadRepository leadRepository;
    @Autowired ReminderRepository reminderRepository;
    @Autowired JwtService jwtService;

    @Test
    void archivingClientSetsArchivedFlag() throws Exception {
        TestData data = createData();

        mockMvc.perform(post("/api/clients/{id}/archive", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.archived").value(true))
                .andExpect(jsonPath("$.data.archivedAt").isNotEmpty());

        Client refreshed = clientRepository.findById(data.client().getId()).orElseThrow();
        assertThat(refreshed.isArchived()).isTrue();
        assertThat(refreshed.getArchivedAt()).isNotNull();
    }

    @Test
    void archivingClientCascadesToLeads() throws Exception {
        TestData data = createData();
        Lead lead1 = createLead(data.company(), data.client(), data.owner());
        Lead lead2 = createLead(data.company(), data.client(), data.owner());

        mockMvc.perform(post("/api/clients/{id}/archive", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk());

        Lead refreshed1 = leadRepository.findById(lead1.getId()).orElseThrow();
        Lead refreshed2 = leadRepository.findById(lead2.getId()).orElseThrow();
        assertThat(refreshed1.isArchived()).isTrue();
        assertThat(refreshed2.isArchived()).isTrue();
    }

    @Test
    void archivingClientCascadesToReminders() throws Exception {
        TestData data = createData();
        Lead lead = createLead(data.company(), data.client(), data.owner());
        Reminder directReminder = createReminder(data.company(), null, data.client(), data.owner());
        Reminder leadReminder = createReminder(data.company(), lead, data.client(), data.owner());

        mockMvc.perform(post("/api/clients/{id}/archive", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk());

        Reminder r1 = reminderRepository.findById(directReminder.getId()).orElseThrow();
        Reminder r2 = reminderRepository.findById(leadReminder.getId()).orElseThrow();
        assertThat(r1.isArchived()).isTrue();
        assertThat(r2.isArchived()).isTrue();
    }

    @Test
    void archivedClientDisappearsFromActiveList() throws Exception {
        TestData data = createData();

        mockMvc.perform(get("/api/clients")
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[?(@.id == " + data.client().getId() + ")]").isNotEmpty());

        mockMvc.perform(post("/api/clients/{id}/archive", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/clients")
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[?(@.id == " + data.client().getId() + ")]").isEmpty());
    }

    @Test
    void archivedLeadDisappearsFromActiveList() throws Exception {
        TestData data = createData();
        Lead lead = createLead(data.company(), data.client(), data.owner());

        mockMvc.perform(get("/api/leads")
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[?(@.id == " + lead.getId() + ")]").isNotEmpty());

        mockMvc.perform(post("/api/clients/{id}/archive", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/leads")
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[?(@.id == " + lead.getId() + ")]").isEmpty());
    }

    @Test
    void archivedReminderDisappearsFromActiveList() throws Exception {
        TestData data = createData();
        Reminder reminder = createReminder(data.company(), null, data.client(), data.owner());

        mockMvc.perform(get("/api/reminders")
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[?(@.id == " + reminder.getId() + ")]").isNotEmpty());

        mockMvc.perform(post("/api/clients/{id}/archive", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/reminders")
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[?(@.id == " + reminder.getId() + ")]").isEmpty());
    }

    @Test
    void restoreClientDoesNotAutomaticallyRestoreLeads() throws Exception {
        TestData data = createData();
        Lead lead = createLead(data.company(), data.client(), data.owner());

        mockMvc.perform(post("/api/clients/{id}/archive", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/clients/{id}/restore", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.archived").value(false));

        Lead refreshedLead = leadRepository.findById(lead.getId()).orElseThrow();
        assertThat(refreshedLead.isArchived()).isTrue();
    }

    @Test
    void cannotCreateLeadForArchivedClient() throws Exception {
        TestData data = createData();

        mockMvc.perform(post("/api/clients/{id}/archive", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + data.ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leadJson(data.client().getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void cannotCreateReminderForArchivedClient() throws Exception {
        TestData data = createData();

        mockMvc.perform(post("/api/clients/{id}/archive", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + data.ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reminderJson(null, data.client().getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void cannotCreateReminderForArchivedLead() throws Exception {
        TestData data = createData();
        Lead lead = createLead(data.company(), data.client(), data.owner());

        mockMvc.perform(post("/api/clients/{id}/archive", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk());

        // Restore the client so the lead is the only problem
        mockMvc.perform(post("/api/clients/{id}/restore", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + data.ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reminderJson(lead.getId(), null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void archivedLeadRemainsAccessibleByDirectId() throws Exception {
        TestData data = createData();
        Lead lead = createLead(data.company(), data.client(), data.owner());

        mockMvc.perform(post("/api/clients/{id}/archive", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/leads/{id}", lead.getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(lead.getId()))
                .andExpect(jsonPath("$.data.archived").value(true));
    }

    @Test
    void crossCompanyArchiveReturnsNotFound() throws Exception {
        TestData dataA = createData();
        TestData dataB = createData();

        mockMvc.perform(post("/api/clients/{id}/archive", dataA.client().getId())
                        .header("Authorization", "Bearer " + dataB.ownerToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    void archiveIsIdempotent() throws Exception {
        TestData data = createData();

        mockMvc.perform(post("/api/clients/{id}/archive", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/clients/{id}/archive", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.archived").value(true));
    }

    // --- helpers ---

    private Lead createLead(Company company, Client client, User assignedTo) {
        long n = COUNTER.incrementAndGet();
        Lead lead = new Lead(company, client, null, assignedTo, "Customer " + n, "+1555" + n,
                "Phone", null, "Screen crack", null, null, null);
        return leadRepository.save(lead);
    }

    private Reminder createReminder(Company company, Lead lead, Client client, User createdBy) {
        Reminder reminder = new Reminder(company, lead, client, null,
                "Call client", "Follow up", Instant.now().plusSeconds(3600), createdBy);
        return reminderRepository.save(reminder);
    }

    private TestData createData() {
        long id = COUNTER.incrementAndGet();
        Company company = companyRepository.save(new Company("ArchiveCo " + id));
        User owner = userRepository.save(new User(company, "owner-" + id + "@archive.test", "hash", "Owner " + id, UserRole.OWNER));
        Client client = clientRepository.save(new Client(company, "Client " + id, "+1555" + id, null, null, null));
        return new TestData(company, owner, client, jwtService.createAccessToken(owner));
    }

    private String leadJson(Long clientId) {
        return """
                {
                  "clientId": %d,
                  "customerName": "Test Customer",
                  "customerPhone": "+15559990001",
                  "deviceType": "Phone",
                  "problemDescription": "Test problem here",
                  "source": "Walk-in"
                }
                """.formatted(clientId);
    }

    private String reminderJson(Long leadId, Long clientId) {
        return """
                {
                  "leadId": %s,
                  "clientId": %s,
                  "title": "Follow up call",
                  "dueAt": "2099-01-01T12:00:00Z"
                }
                """.formatted(leadId == null ? "null" : leadId, clientId == null ? "null" : clientId);
    }

    private record TestData(Company company, User owner, Client client, String ownerToken) {}
}
