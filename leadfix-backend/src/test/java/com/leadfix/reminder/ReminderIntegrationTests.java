package com.leadfix.reminder;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.leadfix.user.entity.User;
import com.leadfix.user.entity.UserRole;
import com.leadfix.user.repository.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leadfixreminders;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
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
class ReminderIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void createReminderForLead() throws Exception {
        String token = register("reminder-lead@example.com");
        long leadId = createLead(token, "Reminder Lead", "+15553000001");

        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reminderJson(leadId, null, null, "Call customer", "Discuss parts", futureDueAt())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.leadId").value(leadId))
                .andExpect(jsonPath("$.data.status").value("OPEN"));
    }

    @Test
    void assignedReminderResponseIncludesUserDisplayFields() throws Exception {
        String ownerEmail = "reminder-assignee-owner@example.com";
        String token = register(ownerEmail);
        User owner = userRepository.findByEmailIgnoreCase(ownerEmail).orElseThrow();
        User technician = createUser(owner, "reminder-assignee-tech@example.com", "Reminder Tech", UserRole.TECHNICIAN);
        long leadId = createLead(token, null, technician.getId(), "Assigned Reminder Lead", "+15553000021");

        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reminderJson(leadId, null, technician.getId(), "Assigned follow-up", null, futureDueAt())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assignedToUserId").value(technician.getId()))
                .andExpect(jsonPath("$.data.assignedToUserName").value("Reminder Tech"))
                .andExpect(jsonPath("$.data.assignedToUserEmail").value("reminder-assignee-tech@example.com"))
                .andExpect(jsonPath("$.data.assignedToUserRole").value("TECHNICIAN"));
    }

    @Test
    void ownerCanAssignReminderToMultipleEmployees() throws Exception {
        String ownerEmail = "reminder-multi-owner@example.com";
        String token = register(ownerEmail);
        User owner = userRepository.findByEmailIgnoreCase(ownerEmail).orElseThrow();
        User firstTechnician = createUser(owner, "reminder-multi-a@example.com", "Reminder Multi A", UserRole.TECHNICIAN);
        User secondTechnician = createUser(owner, "reminder-multi-b@example.com", "Reminder Multi B", UserRole.TECHNICIAN);
        long clientId = createClient(token, "Multi Reminder Client", "+15553000081");
        long leadId = createLead(token, clientId, firstTechnician.getId(), "Multi Reminder Lead", "+15553000082");

        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "leadId": %d,
                                  "clientId": %d,
                                  "assignedToUserId": %d,
                                  "assigneeIds": [%d, %d],
                                  "title": "Multi reminder",
                                  "description": "Shared follow-up",
                                  "dueAt": "%s"
                                }
                                """.formatted(
                                leadId,
                                clientId,
                                firstTechnician.getId(),
                                firstTechnician.getId(),
                                secondTechnician.getId(),
                                futureDueAt()
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assignedToUserId").value(firstTechnician.getId()))
                .andExpect(jsonPath("$.data.assignees", hasSize(2)))
                .andExpect(jsonPath("$.data.assignees[1].id").value(secondTechnician.getId()));
    }

    @Test
    void ownerCanBeResponsibleEmployeeForCompanyWideReminderTargets() throws Exception {
        String ownerEmail = "reminder-owner-scope@example.com";
        String token = register(ownerEmail);
        User owner = userRepository.findByEmailIgnoreCase(ownerEmail).orElseThrow();
        long clientId = createClient(token, "Owner Scope Client", "+15553000071");
        long leadId = createLead(token, clientId, null, "Owner Scope Lead", "+15553000072");

        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reminderJson(leadId, clientId, owner.getId(), "Owner reminder", "Owner can own reminders", futureDueAt())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assignedToUserId").value(owner.getId()))
                .andExpect(jsonPath("$.data.leadId").value(leadId))
                .andExpect(jsonPath("$.data.clientId").value(clientId));
    }

    @Test
    void createReminderForClient() throws Exception {
        String token = register("reminder-client@example.com");
        long clientId = createClient(token, "Reminder Client", "+15553000002");

        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reminderJson(null, clientId, null, "Follow up", null, futureDueAt())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.clientId").value(clientId))
                .andExpect(jsonPath("$.data.title").value("Follow up"));
    }

    @Test
    void createReminderWithBothLeadAndClient() throws Exception {
        String token = register("reminder-both@example.com");
        long clientId = createClient(token, "Both Client", "+15553000003");
        long leadId = createLead(token, clientId, null, "Both Lead", "+15553000004");

        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reminderJson(leadId, clientId, null, "Check both", null, futureDueAt())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.leadId").value(leadId))
                .andExpect(jsonPath("$.data.clientId").value(clientId));
    }

    @Test
    void rejectReminderClientNotAccessibleToAssignedEmployee() throws Exception {
        String ownerEmail = "reminder-client-access-owner@example.com";
        String token = register(ownerEmail);
        User owner = userRepository.findByEmailIgnoreCase(ownerEmail).orElseThrow();
        User technician = createUser(owner, "reminder-client-access-tech@example.com", "Reminder Tech", UserRole.TECHNICIAN);
        long clientId = createClient(token, "Inaccessible Client", "+15553000031");

        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reminderJson(null, clientId, technician.getId(), "Blocked client", null, futureDueAt())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void rejectReminderLeadNotAccessibleToAssignedEmployee() throws Exception {
        String ownerEmail = "reminder-lead-access-owner@example.com";
        String token = register(ownerEmail);
        User owner = userRepository.findByEmailIgnoreCase(ownerEmail).orElseThrow();
        User technician = createUser(owner, "reminder-lead-access-tech@example.com", "Reminder Tech", UserRole.TECHNICIAN);
        User otherTechnician = createUser(owner, "reminder-lead-access-other@example.com", "Other Tech", UserRole.TECHNICIAN);
        long leadId = createLead(token, null, otherTechnician.getId(), "Other Tech Lead", "+15553000032");

        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reminderJson(leadId, null, technician.getId(), "Blocked lead", null, futureDueAt())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void rejectReminderWhenLeadDoesNotBelongToSelectedClient() throws Exception {
        String ownerEmail = "reminder-lead-client-owner@example.com";
        String token = register(ownerEmail);
        User owner = userRepository.findByEmailIgnoreCase(ownerEmail).orElseThrow();
        User technician = createUser(owner, "reminder-lead-client-tech@example.com", "Reminder Tech", UserRole.TECHNICIAN);
        long firstClientId = createClient(token, "First Client", "+15553000033");
        long secondClientId = createClient(token, "Second Client", "+15553000034");
        long firstLeadId = createLead(token, firstClientId, technician.getId(), "First Client", "+15553000035");
        createLead(token, secondClientId, technician.getId(), "Second Client", "+15553000036");

        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reminderJson(firstLeadId, secondClientId, technician.getId(), "Mismatched lead", null, futureDueAt())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void rejectReminderWithoutLeadAndClient() throws Exception {
        String token = register("reminder-no-target@example.com");

        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reminderJson(null, null, null, "No target", null, futureDueAt())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void rejectForeignCompanyLeadOrClient() throws Exception {
        String firstToken = register("reminder-foreign-a@example.com");
        String secondToken = register("reminder-foreign-b@example.com");
        long foreignLeadId = createLead(firstToken, "Foreign Lead", "+15553000005");
        long foreignClientId = createClient(firstToken, "Foreign Client", "+15553000006");

        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + secondToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reminderJson(foreignLeadId, null, null, "Foreign lead", null, futureDueAt())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + secondToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reminderJson(null, foreignClientId, null, "Foreign client", null, futureDueAt())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void listRemindersRequiresAuth() throws Exception {
        mockMvc.perform(get("/api/reminders"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void listReturnsOnlyCurrentCompanyReminders() throws Exception {
        String firstToken = register("reminder-tenant-a@example.com");
        String secondToken = register("reminder-tenant-b@example.com");
        long firstLeadId = createLead(firstToken, "Tenant A Reminder", "+15553000007");
        long secondLeadId = createLead(secondToken, "Tenant B Reminder", "+15553000008");
        createReminder(firstToken, firstLeadId, null, "Tenant A reminder", futureDueAt());
        createReminder(secondToken, secondLeadId, null, "Tenant B reminder", futureDueAt());

        mockMvc.perform(get("/api/reminders")
                        .header("Authorization", "Bearer " + firstToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].title").value("Tenant A reminder"));
    }

    @Test
    void getReminderById() throws Exception {
        String token = register("reminder-get@example.com");
        long leadId = createLead(token, "Get Reminder Lead", "+15553000009");
        long reminderId = createReminder(token, leadId, null, "Get me", futureDueAt());

        mockMvc.perform(get("/api/reminders/{id}", reminderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(reminderId))
                .andExpect(jsonPath("$.data.title").value("Get me"));
    }

    @Test
    void updateReminder() throws Exception {
        String token = register("reminder-update@example.com");
        long leadId = createLead(token, "Update Reminder Lead", "+15553000010");
        long reminderId = createReminder(token, leadId, null, "Old title", futureDueAt());

        mockMvc.perform(put("/api/reminders/{id}", reminderId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reminderJson(leadId, null, null, "Updated title", "Updated description", futureDueAt())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Updated title"))
                .andExpect(jsonPath("$.data.description").value("Updated description"));
    }

    @Test
    void completeReminderSetsCompletedAt() throws Exception {
        String token = register("reminder-complete@example.com");
        long leadId = createLead(token, "Complete Reminder Lead", "+15553000011");
        long reminderId = createReminder(token, leadId, null, "Complete me", futureDueAt());

        mockMvc.perform(patch("/api/reminders/{id}/status", reminderId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusJson("COMPLETED")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.completedAt").isNotEmpty());
    }

    @Test
    void cancelReminderSetsStatusCancelled() throws Exception {
        String token = register("reminder-cancel@example.com");
        long leadId = createLead(token, "Cancel Reminder Lead", "+15553000012");
        long reminderId = createReminder(token, leadId, null, "Cancel me", futureDueAt());

        mockMvc.perform(patch("/api/reminders/{id}/status", reminderId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusJson("CANCELLED")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    @Test
    void reopenReminderClearsCompletedAt() throws Exception {
        String token = register("reminder-reopen@example.com");
        long leadId = createLead(token, "Reopen Reminder Lead", "+15553000013");
        long reminderId = createReminder(token, leadId, null, "Reopen me", futureDueAt());
        updateStatus(token, reminderId, "COMPLETED");

        mockMvc.perform(patch("/api/reminders/{id}/status", reminderId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusJson("OPEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.completedAt").doesNotExist());
    }

    @Test
    void filterByStatus() throws Exception {
        String token = register("reminder-status-filter@example.com");
        long leadId = createLead(token, "Status Filter Reminder Lead", "+15553000014");
        long reminderId = createReminder(token, leadId, null, "Completed reminder", futureDueAt());
        createReminder(token, leadId, null, "Open reminder", futureDueAt());
        updateStatus(token, reminderId, "COMPLETED");

        mockMvc.perform(get("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .param("status", "COMPLETED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].status").value("COMPLETED"));
    }

    @Test
    void filterByOverdue() throws Exception {
        String token = register("reminder-overdue@example.com");
        long leadId = createLead(token, "Overdue Reminder Lead", "+15553000015");
        createReminder(token, leadId, null, "Past reminder", Instant.now().minus(2, ChronoUnit.DAYS));
        createReminder(token, leadId, null, "Future reminder", futureDueAt());

        mockMvc.perform(get("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .param("overdue", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].title").value("Past reminder"));
    }

    @Test
    void filterByLeadIdAndClientId() throws Exception {
        String token = register("reminder-target-filter@example.com");
        long leadId = createLead(token, "Lead Target", "+15553000016");
        long clientId = createClient(token, "Client Target", "+15553000017");
        createReminder(token, leadId, null, "Lead reminder", futureDueAt());
        createReminder(token, null, clientId, "Client reminder", futureDueAt());

        mockMvc.perform(get("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .param("leadId", String.valueOf(leadId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].leadId").value(leadId));

        mockMvc.perform(get("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .param("clientId", String.valueOf(clientId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].clientId").value(clientId));
    }

    @Test
    void crossCompanyReminderAccessReturnsNotFound() throws Exception {
        String firstToken = register("reminder-cross-a@example.com");
        String secondToken = register("reminder-cross-b@example.com");
        long leadId = createLead(firstToken, "Cross Reminder Lead", "+15553000018");
        long foreignReminderId = createReminder(firstToken, leadId, null, "Foreign reminder", futureDueAt());

        mockMvc.perform(get("/api/reminders/{id}", foreignReminderId)
                        .header("Authorization", "Bearer " + secondToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void deleteReminder() throws Exception {
        String token = register("reminder-delete@example.com");
        long leadId = createLead(token, "Delete Reminder Lead", "+15553000019");
        long reminderId = createReminder(token, leadId, null, "Delete me", futureDueAt());

        mockMvc.perform(delete("/api/reminders/{id}", reminderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/reminders/{id}", reminderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void reminderActivityRecordsAreCreated() throws Exception {
        String token = register("reminder-activity@example.com");
        long leadId = createLead(token, "Activity Reminder Lead", "+15553000020");
        long reminderId = createReminder(token, leadId, null, "Activity reminder", futureDueAt());
        updateStatus(token, reminderId, "COMPLETED");

        mockMvc.perform(get("/api/activities")
                        .header("Authorization", "Bearer " + token)
                        .param("leadId", String.valueOf(leadId))
                        .param("type", "REMINDER_CREATED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].type").value("REMINDER_CREATED"));

        mockMvc.perform(get("/api/activities")
                        .header("Authorization", "Bearer " + token)
                        .param("leadId", String.valueOf(leadId))
                        .param("type", "REMINDER_COMPLETED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].type").value("REMINDER_COMPLETED"));
    }

    private long createReminder(String token, Long leadId, Long clientId, String title, Instant dueAt) throws Exception {
        String body = mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reminderJson(leadId, clientId, null, title, null, dueAt)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(body).get("data").get("id").asLong();
    }

    private void updateStatus(String token, long reminderId, String status) throws Exception {
        mockMvc.perform(patch("/api/reminders/{id}/status", reminderId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusJson(status)))
                .andExpect(status().isOk());
    }

    private long createLead(String token, String customerName, String customerPhone) throws Exception {
        return createLead(token, null, null, customerName, customerPhone);
    }

    private long createLead(String token, Long clientId, Long assignedToUserId, String customerName, String customerPhone) throws Exception {
        String body = mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clientId": %s,
                                  "assignedToUserId": %s,
                                  "customerName": "%s",
                                  "customerPhone": "%s",
                                  "deviceType": "Phone",
                                  "deviceModel": null,
                                  "problemDescription": "Repair request",
                                  "source": "Website",
                                  "estimatedPrice": null,
                                  "finalPrice": null
                                }
                                """.formatted(jsonNumber(clientId), jsonNumber(assignedToUserId), customerName, customerPhone)))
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

    private String register(String email) throws Exception {
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyName": "Reminder Test Company",
                                  "fullName": "Reminder Owner",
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

    private String reminderJson(Long leadId, Long clientId, Long assignedToUserId, String title, String description, Instant dueAt) {
        return """
                {
                  "leadId": %s,
                  "clientId": %s,
                  "assignedToUserId": %s,
                  "title": "%s",
                  "description": %s,
                  "dueAt": "%s"
                }
                """.formatted(
                jsonNumber(leadId),
                jsonNumber(clientId),
                jsonNumber(assignedToUserId),
                title,
                jsonString(description),
                dueAt
        );
    }

    private User createUser(User owner, String email, String fullName, UserRole role) {
        return userRepository.save(new User(
                owner.getCompany(),
                email,
                passwordEncoder.encode("StrongPassword123"),
                fullName,
                role
        ));
    }

    private String statusJson(String status) {
        return """
                {
                  "status": "%s"
                }
                """.formatted(status);
    }

    private Instant futureDueAt() {
        return Instant.now().plus(2, ChronoUnit.DAYS);
    }

    private String jsonNumber(Long value) {
        return value == null ? "null" : value.toString();
    }

    private String jsonString(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }
}
