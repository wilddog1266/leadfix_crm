package com.leadfix.repair;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leadfix.user.entity.User;
import com.leadfix.user.entity.UserRole;
import com.leadfix.user.repository.UserRepository;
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
        "spring.datasource.url=jdbc:h2:mem:leadfixrepair;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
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
class RepairEventIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void createAndListRepairEvents() throws Exception {
        String token = register("repair-event-create@example.com");
        long leadId = createLead(token);

        mockMvc.perform(post("/api/leads/{leadId}/timeline", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type": "DEVICE_RECEIVED", "description": "Device accepted at reception"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.type").value("DEVICE_RECEIVED"))
                .andExpect(jsonPath("$.data.description").value("Device accepted at reception"))
                .andExpect(jsonPath("$.data.actorUserId").isNumber())
                .andExpect(jsonPath("$.data.actorName").isNotEmpty())
                .andExpect(jsonPath("$.data.createdAt").isNotEmpty());

        mockMvc.perform(post("/api/leads/{leadId}/timeline", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type": "DIAGNOSIS_STARTED", "description": null}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/leads/{leadId}/timeline", leadId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].type").value("DEVICE_RECEIVED"))
                .andExpect(jsonPath("$.data[1].type").value("DIAGNOSIS_STARTED"));
    }

    @Test
    void updateRepairEventDescription() throws Exception {
        String token = register("repair-event-update@example.com");
        long leadId = createLead(token);
        long eventId = createEvent(token, leadId, "CUSTOM_NOTE", "Initial note");

        mockMvc.perform(put("/api/leads/{leadId}/timeline/{eventId}", leadId, eventId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description": "Updated note"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.description").value("Updated note"));
    }

    @Test
    void deleteRepairEventByOwner() throws Exception {
        String token = register("repair-event-delete@example.com");
        long leadId = createLead(token);
        long eventId = createEvent(token, leadId, "DIAGNOSIS_COMPLETED", "Screen connector cracked");

        mockMvc.perform(delete("/api/leads/{leadId}/timeline/{eventId}", leadId, eventId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/leads/{leadId}/timeline", leadId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    void technicianCanCreateEventOnAssignedLead() throws Exception {
        String ownerEmail = "repair-tech-owner@example.com";
        String ownerToken = register(ownerEmail);
        User owner = userRepository.findByEmailIgnoreCase(ownerEmail).orElseThrow();
        User technician = createUser(owner, "repair-tech@example.com", "Repair Tech", UserRole.TECHNICIAN);
        String techToken = login("repair-tech@example.com");
        long leadId = createLeadAssigned(ownerToken, technician.getId());

        mockMvc.perform(post("/api/leads/{leadId}/timeline", leadId)
                        .header("Authorization", "Bearer " + techToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type": "REPAIR_STARTED", "description": "Starting repair"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.type").value("REPAIR_STARTED"));
    }

    @Test
    void technicianCannotDeleteEvent() throws Exception {
        String ownerEmail = "repair-tech-nodelete-owner@example.com";
        String ownerToken = register(ownerEmail);
        User owner = userRepository.findByEmailIgnoreCase(ownerEmail).orElseThrow();
        User technician = createUser(owner, "repair-tech-nodelete@example.com", "Repair Tech", UserRole.TECHNICIAN);
        String techToken = login("repair-tech-nodelete@example.com");
        long leadId = createLeadAssigned(ownerToken, technician.getId());
        long eventId = createEvent(techToken, leadId, "CUSTOM_NOTE", "Tech note");

        mockMvc.perform(delete("/api/leads/{leadId}/timeline/{eventId}", leadId, eventId)
                        .header("Authorization", "Bearer " + techToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void technicianCanEditOwnEvent() throws Exception {
        String ownerEmail = "repair-tech-edit-owner@example.com";
        String ownerToken = register(ownerEmail);
        User owner = userRepository.findByEmailIgnoreCase(ownerEmail).orElseThrow();
        User technician = createUser(owner, "repair-tech-edit@example.com", "Repair Tech Edit", UserRole.TECHNICIAN);
        String techToken = login("repair-tech-edit@example.com");
        long leadId = createLeadAssigned(ownerToken, technician.getId());
        long eventId = createEvent(techToken, leadId, "CUSTOM_NOTE", "Original");

        mockMvc.perform(put("/api/leads/{leadId}/timeline/{eventId}", leadId, eventId)
                        .header("Authorization", "Bearer " + techToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description": "Edited by tech"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.description").value("Edited by tech"));
    }

    @Test
    void crossCompanyAccessReturnsNotFound() throws Exception {
        String firstToken = register("repair-cross-a@example.com");
        String secondToken = register("repair-cross-b@example.com");
        long leadId = createLead(firstToken);
        createEvent(firstToken, leadId, "DEVICE_RECEIVED", "Received");

        mockMvc.perform(get("/api/leads/{leadId}/timeline", leadId)
                        .header("Authorization", "Bearer " + secondToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidEventTypeReturns400() throws Exception {
        String token = register("repair-invalid-type@example.com");
        long leadId = createLead(token);

        mockMvc.perform(post("/api/leads/{leadId}/timeline", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type": "INVALID_TYPE", "description": "test"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void newLeadStatusesWorkInStatusUpdate() throws Exception {
        String token = register("repair-new-status@example.com");
        long leadId = createLead(token);

        mockMvc.perform(patch("/api/leads/{id}/status", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "RECEIVED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RECEIVED"));

        mockMvc.perform(patch("/api/leads/{id}/status", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "DIAGNOSIS"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DIAGNOSIS"));
    }

    @Test
    void repairDetailsFieldsInLeadResponse() throws Exception {
        String token = register("repair-details-fields@example.com");
        long leadId = createLead(token);

        mockMvc.perform(put("/api/leads/{id}", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerName": "Repair Customer",
                                  "customerPhone": "+15551234567",
                                  "deviceType": "Phone",
                                  "deviceModel": "iPhone 15",
                                  "problemDescription": "Cracked screen",
                                  "source": "Walk-in",
                                  "estimatedPrice": null,
                                  "finalPrice": null,
                                  "diagnosis": "Screen connector damaged",
                                  "workPerformed": "Replaced screen assembly",
                                  "technicianNotes": "Customer picked up same day"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.diagnosis").value("Screen connector damaged"))
                .andExpect(jsonPath("$.data.workPerformed").value("Replaced screen assembly"))
                .andExpect(jsonPath("$.data.technicianNotes").value("Customer picked up same day"));

        mockMvc.perform(get("/api/leads/{id}", leadId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.diagnosis").value("Screen connector damaged"))
                .andExpect(jsonPath("$.data.workPerformed").value("Replaced screen assembly"))
                .andExpect(jsonPath("$.data.technicianNotes").value("Customer picked up same day"));
    }

    private long createLead(String token) throws Exception {
        String body = mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerName": "Repair Customer",
                                  "customerPhone": "+15551000001",
                                  "deviceType": "Phone",
                                  "deviceModel": "iPhone 13",
                                  "problemDescription": "Broken screen",
                                  "source": "Website"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("data").get("id").asLong();
    }

    private long createLeadAssigned(String token, Long assigneeId) throws Exception {
        String body = mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "assigneeIds": [%d],
                                  "customerName": "Assigned Customer",
                                  "customerPhone": "+15551000002",
                                  "deviceType": "Phone",
                                  "deviceModel": "Galaxy S24",
                                  "problemDescription": "Battery drain",
                                  "source": "Walk-in"
                                }
                                """.formatted(assigneeId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("data").get("id").asLong();
    }

    private long createEvent(String token, long leadId, String type, String description) throws Exception {
        String descJson = description == null ? "null" : "\"" + description + "\"";
        String body = mockMvc.perform(post("/api/leads/{leadId}/timeline", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type": "%s", "description": %s}
                                """.formatted(type, descJson)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("data").get("id").asLong();
    }

    private String register(String email) throws Exception {
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyName": "Repair Test Company",
                                  "fullName": "Repair Owner",
                                  "email": "%s",
                                  "password": "StrongPassword123"
                                }
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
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
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("data").get("accessToken").asText();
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
}
