package com.leadfix.activity;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leadfixactivity;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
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
class ActivityNoteIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void createNoteForLead() throws Exception {
        String token = register("note-create@example.com");
        long leadId = createLead(token, "Note Lead", "+15552000001");

        mockMvc.perform(post("/api/leads/{leadId}/notes", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(noteJson("Customer approved repair.")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.leadId").value(leadId))
                .andExpect(jsonPath("$.data.content").value("Customer approved repair."));
    }

    @Test
    void listNotesForLead() throws Exception {
        String token = register("note-list@example.com");
        long leadId = createLead(token, "List Notes Lead", "+15552000002");
        createNote(token, leadId, "First note");
        createNote(token, leadId, "Second note");

        mockMvc.perform(get("/api/leads/{leadId}/notes", leadId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].content").value("First note"))
                .andExpect(jsonPath("$.data[1].content").value("Second note"));
    }

    @Test
    void updateNote() throws Exception {
        String token = register("note-update@example.com");
        long leadId = createLead(token, "Update Note Lead", "+15552000003");
        long noteId = createNote(token, leadId, "Old note");

        mockMvc.perform(put("/api/leads/{leadId}/notes/{noteId}", leadId, noteId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(noteJson("Updated note")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("Updated note"));
    }

    @Test
    void deleteNote() throws Exception {
        String token = register("note-delete@example.com");
        long leadId = createLead(token, "Delete Note Lead", "+15552000004");
        long noteId = createNote(token, leadId, "Temporary note");

        mockMvc.perform(delete("/api/leads/{leadId}/notes/{noteId}", leadId, noteId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/leads/{leadId}/notes/{noteId}", leadId, noteId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void noteForForeignCompanyLeadReturnsNotFound() throws Exception {
        String firstToken = register("note-foreign-a@example.com");
        String secondToken = register("note-foreign-b@example.com");
        long foreignLeadId = createLead(firstToken, "Foreign Note Lead", "+15552000005");

        mockMvc.perform(post("/api/leads/{leadId}/notes", foreignLeadId)
                        .header("Authorization", "Bearer " + secondToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(noteJson("Should not attach")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void getLeadActivities() throws Exception {
        String token = register("activity-lead@example.com");
        long leadId = createLead(token, "Activity Lead", "+15552000006");
        createNote(token, leadId, "Activity note");

        mockMvc.perform(get("/api/leads/{leadId}/activities", leadId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.data.totalElements", greaterThanOrEqualTo(2)));
    }

    @Test
    void leadCreatedCreatesActivity() throws Exception {
        String token = register("activity-lead-created@example.com");
        long leadId = createLead(token, "Created Activity Lead", "+15552000007");

        mockMvc.perform(get("/api/leads/{leadId}/activities", leadId)
                        .header("Authorization", "Bearer " + token)
                        .param("type", "LEAD_CREATED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].type").value("LEAD_CREATED"));
    }

    @Test
    void leadStatusChangedCreatesActivity() throws Exception {
        String token = register("activity-status@example.com");
        long leadId = createLead(token, "Status Activity Lead", "+15552000008");

        mockMvc.perform(patch("/api/leads/{leadId}/status", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "IN_PROGRESS"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/leads/{leadId}/activities", leadId)
                        .header("Authorization", "Bearer " + token)
                        .param("type", "LEAD_STATUS_CHANGED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].type").value("LEAD_STATUS_CHANGED"));
    }

    @Test
    void noteCreatedCreatesActivity() throws Exception {
        String token = register("activity-note-created@example.com");
        long leadId = createLead(token, "Note Activity Lead", "+15552000009");
        createNote(token, leadId, "Activity note");

        mockMvc.perform(get("/api/leads/{leadId}/activities", leadId)
                        .header("Authorization", "Bearer " + token)
                        .param("type", "NOTE_CREATED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].type").value("NOTE_CREATED"));
    }

    @Test
    void activityListRequiresAuth() throws Exception {
        mockMvc.perform(get("/api/activities"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void activityListReturnsOnlyCurrentCompanyActivities() throws Exception {
        String firstToken = register("activity-tenant-a@example.com");
        String secondToken = register("activity-tenant-b@example.com");
        createLead(firstToken, "Tenant A Activity", "+15552000010");
        createLead(secondToken, "Tenant B Activity", "+15552000011");

        mockMvc.perform(get("/api/activities")
                        .header("Authorization", "Bearer " + firstToken)
                        .param("type", "LEAD_CREATED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].message").value("Lead created"));
    }

    @Test
    void activityListFiltersByActorUser() throws Exception {
        String token = register("activity-actor-filter@example.com");
        createLead(token, "Actor Filter Lead", "+15552000017");

        String body = mockMvc.perform(get("/api/activities")
                        .header("Authorization", "Bearer " + token)
                        .param("type", "LEAD_CREATED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long actorUserId = objectMapper.readTree(body).get("data").get("content").get(0).get("actorUserId").asLong();

        mockMvc.perform(get("/api/activities")
                        .header("Authorization", "Bearer " + token)
                        .param("type", "LEAD_CREATED")
                        .param("actorUserId", String.valueOf(actorUserId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].actorUserId").value(actorUserId));
    }

    @Test
    void activityListFiltersByCreatedDateRange() throws Exception {
        String token = register("activity-date-filter@example.com");
        createLead(token, "Date Filter Lead", "+15552000018");

        mockMvc.perform(get("/api/activities")
                        .header("Authorization", "Bearer " + token)
                        .param("type", "LEAD_CREATED")
                        .param("createdFrom", Instant.now().minus(1, ChronoUnit.HOURS).toString())
                        .param("createdTo", Instant.now().plus(1, ChronoUnit.HOURS).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)));

        mockMvc.perform(get("/api/activities")
                        .header("Authorization", "Bearer " + token)
                        .param("type", "LEAD_CREATED")
                        .param("createdTo", Instant.now().minus(1, ChronoUnit.HOURS).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(0)));
    }

    @Test
    void crossCompanyActivityAccessIsNotPossible() throws Exception {
        String firstToken = register("activity-cross-a@example.com");
        String secondToken = register("activity-cross-b@example.com");
        long foreignLeadId = createLead(firstToken, "Foreign Activity Lead", "+15552000012");

        mockMvc.perform(get("/api/leads/{leadId}/activities", foreignLeadId)
                        .header("Authorization", "Bearer " + secondToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        mockMvc.perform(get("/api/activities")
                        .header("Authorization", "Bearer " + secondToken)
                        .param("leadId", String.valueOf(foreignLeadId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void activityResponseIncludesActorAndLeadNames() throws Exception {
        String token = register("activity-enriched-lead@example.com");
        long leadId = createLead(token, "Enriched Lead", "+15552000013");

        mockMvc.perform(get("/api/activities")
                        .header("Authorization", "Bearer " + token)
                        .param("type", "LEAD_CREATED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].actorName").value("Activity Owner"))
                .andExpect(jsonPath("$.data.content[0].actorEmail").value("activity-enriched-lead@example.com"))
                .andExpect(jsonPath("$.data.content[0].leadId").value(leadId))
                .andExpect(jsonPath("$.data.content[0].leadTitle").value("Enriched Lead — Phone"))
                .andExpect(jsonPath("$.data.content[0].leadCustomerName").value("Enriched Lead"))
                .andExpect(jsonPath("$.data.content[0].leadCustomerPhone").value("+15552000013"));
    }

    @Test
    void activityResponseIncludesClientName() throws Exception {
        String token = register("activity-enriched-client@example.com");
        long clientId = createClient(token, "Enriched Client", "+15552000014");

        mockMvc.perform(get("/api/activities")
                        .header("Authorization", "Bearer " + token)
                        .param("type", "CLIENT_CREATED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].clientId").value(clientId))
                .andExpect(jsonPath("$.data.content[0].clientName").value("Enriched Client"))
                .andExpect(jsonPath("$.data.content[0].clientPhone").value("+15552000014"));
    }

    @Test
    void reminderActivityResponseIncludesReminderTitleWhenReminderExists() throws Exception {
        String token = register("activity-enriched-reminder@example.com");
        long leadId = createLead(token, "Reminder Enriched Lead", "+15552000015");
        long reminderId = createReminder(token, leadId, null, "Call customer", futureDueAt());

        mockMvc.perform(get("/api/activities")
                        .header("Authorization", "Bearer " + token)
                        .param("type", "REMINDER_CREATED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].reminderTitle").value("Call customer"))
                .andExpect(jsonPath("$.data.content[0].reminderDueAt").isNotEmpty())
                .andExpect(jsonPath("$.data.content[0].metadataJson").value(org.hamcrest.Matchers.containsString("\"reminderId\":\"" + reminderId + "\"")));
    }

    @Test
    void deletedReminderActivityReturnsFallbackMetadata() throws Exception {
        String token = register("activity-deleted-reminder@example.com");
        long leadId = createLead(token, "Deleted Reminder Lead", "+15552000016");
        long reminderId = createReminder(token, leadId, null, "Deleted reminder title", futureDueAt());

        mockMvc.perform(delete("/api/reminders/{id}", reminderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/activities")
                        .header("Authorization", "Bearer " + token)
                        .param("type", "REMINDER_DELETED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].reminderTitle").value("Deleted reminder title"))
                .andExpect(jsonPath("$.data.content[0].reminderDueAt").isNotEmpty())
                .andExpect(jsonPath("$.data.content[0].leadTitle").value("Deleted Reminder Lead — Phone"));
    }

    private long createNote(String token, long leadId, String content) throws Exception {
        String body = mockMvc.perform(post("/api/leads/{leadId}/notes", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(noteJson(content)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(body).get("data").get("id").asLong();
    }

    private long createLead(String token, String customerName, String customerPhone) throws Exception {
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
                                  "estimatedPrice": null,
                                  "finalPrice": null
                                }
                                """.formatted(customerName, customerPhone)))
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
                                  "source": "Walk-in",
                                  "notes": null
                                }
                                """.formatted(fullName, phone)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(body).get("data").get("id").asLong();
    }

    private long createReminder(String token, Long leadId, Long clientId, String title, Instant dueAt) throws Exception {
        String body = mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "leadId": %s,
                                  "clientId": %s,
                                  "assignedToUserId": null,
                                  "title": "%s",
                                  "description": null,
                                  "dueAt": "%s"
                                }
                                """.formatted(jsonNumber(leadId), jsonNumber(clientId), title, dueAt)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(body).get("data").get("id").asLong();
    }

    private String register(String email) throws Exception {
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyName": "Activity Test Company",
                                  "fullName": "Activity Owner",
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

    private String noteJson(String content) {
        return """
                {
                  "content": "%s"
                }
                """.formatted(content);
    }

    private Instant futureDueAt() {
        return Instant.now().plus(2, ChronoUnit.DAYS);
    }

    private String jsonNumber(Long value) {
        return value == null ? "null" : value.toString();
    }
}
