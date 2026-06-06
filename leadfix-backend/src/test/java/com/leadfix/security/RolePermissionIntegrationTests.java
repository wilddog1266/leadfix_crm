package com.leadfix.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leadfix.common.security.JwtService;
import com.leadfix.company.entity.Company;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leadfixroles;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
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
        "app.file-storage.dir=target/test-uploads/roles"
})
@AutoConfigureMockMvc
class RolePermissionIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Test
    void managerCanManageClientsLeadsAndReminders() throws Exception {
        User owner = registerOwner("manager-workspace-owner@example.com");
        String managerToken = createUserToken(owner.getCompany(), "manager-workspace@example.com", UserRole.MANAGER);

        long clientId = createClient(managerToken, "Manager Client", "+15557000001");
        long leadId = createLead(managerToken, clientId, null, "Manager Lead", "+15557000001");

        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "leadId": %d,
                                  "clientId": %d,
                                  "assignedToUserId": null,
                                  "title": "Manager follow-up",
                                  "description": null,
                                  "dueAt": "2026-05-24T12:00:00Z"
                                }
                                """.formatted(leadId, clientId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Manager follow-up"));
    }

    @Test
    void technicianCannotCreateOrDeleteClients() throws Exception {
        User owner = registerOwner("technician-client-owner@example.com");
        String technicianToken = createUserToken(owner.getCompany(), "technician-client@example.com", UserRole.TECHNICIAN);

        mockMvc.perform(post("/api/clients")
                        .header("Authorization", "Bearer " + technicianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clientJson("Tech Client", "+15557000002")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void technicianSeesOnlyAssignedLeads() throws Exception {
        User owner = registerOwner("technician-assigned-owner@example.com");
        String ownerToken = jwtService.createAccessToken(owner);
        User technician = createUser(owner.getCompany(), "technician-assigned@example.com", UserRole.TECHNICIAN);
        User otherTechnician = createUser(owner.getCompany(), "technician-other@example.com", UserRole.TECHNICIAN);
        String technicianToken = jwtService.createAccessToken(technician);

        createLead(ownerToken, null, technician.getId(), "Assigned Lead", "+15557000003");
        createLead(ownerToken, null, otherTechnician.getId(), "Other Lead", "+15557000004");

        mockMvc.perform(get("/api/leads")
                        .header("Authorization", "Bearer " + technicianToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].customerName").value("Assigned Lead"));
    }

    @Test
    void technicianCannotAccessOtherLead() throws Exception {
        User owner = registerOwner("technician-other-lead-owner@example.com");
        String ownerToken = jwtService.createAccessToken(owner);
        User technician = createUser(owner.getCompany(), "technician-denied@example.com", UserRole.TECHNICIAN);
        User otherTechnician = createUser(owner.getCompany(), "technician-denied-other@example.com", UserRole.TECHNICIAN);
        String technicianToken = jwtService.createAccessToken(technician);
        long otherLeadId = createLead(ownerToken, null, otherTechnician.getId(), "Forbidden Lead", "+15557000005");

        mockMvc.perform(get("/api/leads/{id}", otherLeadId)
                        .header("Authorization", "Bearer " + technicianToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void technicianCanUpdateStatusOfAssignedLead() throws Exception {
        User owner = registerOwner("technician-status-owner@example.com");
        String ownerToken = jwtService.createAccessToken(owner);
        User technician = createUser(owner.getCompany(), "technician-status@example.com", UserRole.TECHNICIAN);
        String technicianToken = jwtService.createAccessToken(technician);
        long leadId = createLead(ownerToken, null, technician.getId(), "Status Lead", "+15557000006");

        mockMvc.perform(patch("/api/leads/{id}/status", leadId)
                        .header("Authorization", "Bearer " + technicianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "IN_PROGRESS"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"));
    }

    @Test
    void technicianCanAddNoteToAssignedLead() throws Exception {
        User owner = registerOwner("technician-note-owner@example.com");
        String ownerToken = jwtService.createAccessToken(owner);
        User technician = createUser(owner.getCompany(), "technician-note@example.com", UserRole.TECHNICIAN);
        String technicianToken = jwtService.createAccessToken(technician);
        long leadId = createLead(ownerToken, null, technician.getId(), "Note Lead", "+15557000007");

        mockMvc.perform(post("/api/leads/{leadId}/notes", leadId)
                        .header("Authorization", "Bearer " + technicianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "content": "Technician diagnostic note"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("Technician diagnostic note"));
    }

    @Test
    void technicianCannotAccessDashboard() throws Exception {
        User owner = registerOwner("technician-dashboard-owner@example.com");
        String technicianToken = createUserToken(owner.getCompany(), "technician-dashboard@example.com", UserRole.TECHNICIAN);

        mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", "Bearer " + technicianToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void crossCompanyStillReturnsNotFound() throws Exception {
        User firstOwner = registerOwner("role-cross-a@example.com");
        String firstOwnerToken = jwtService.createAccessToken(firstOwner);
        User secondOwner = registerOwner("role-cross-b@example.com");
        String secondManagerToken = createUserToken(secondOwner.getCompany(), "role-cross-manager@example.com", UserRole.MANAGER);
        long foreignLeadId = createLead(firstOwnerToken, null, null, "Foreign Lead", "+15557000008");

        mockMvc.perform(get("/api/leads/{id}", foreignLeadId)
                        .header("Authorization", "Bearer " + secondManagerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    private User registerOwner(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyName": "Role Test Company",
                                  "fullName": "Role Owner",
                                  "email": "%s",
                                  "password": "StrongPassword123"
                                }
                                """.formatted(email)))
                .andExpect(status().isOk());

        return userRepository.findByEmailIgnoreCase(email).orElseThrow();
    }

    private String createUserToken(Company company, String email, UserRole role) {
        return jwtService.createAccessToken(createUser(company, email, role));
    }

    private User createUser(Company company, String email, UserRole role) {
        return userRepository.save(new User(
                company,
                email,
                passwordEncoder.encode("StrongPassword123"),
                role.name() + " User",
                role
        ));
    }

    private long createClient(String token, String fullName, String phone) throws Exception {
        String response = mockMvc.perform(post("/api/clients")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clientJson(fullName, phone)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response).get("data").get("id").asLong();
    }

    private String clientJson(String fullName, String phone) {
        return """
                {
                  "fullName": "%s",
                  "phone": "%s",
                  "email": null,
                  "source": "Walk-in",
                  "notes": null
                }
                """.formatted(fullName, phone);
    }

    private long createLead(String token, Long clientId, Long assignedToUserId, String customerName, String customerPhone) throws Exception {
        String response = mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clientId": %s,
                                  "assignedToUserId": %s,
                                  "customerName": "%s",
                                  "customerPhone": "%s",
                                  "deviceType": "Phone",
                                  "deviceModel": "iPhone 13",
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
        JsonNode data = objectMapper.readTree(response).get("data");
        return data.get("id").asLong();
    }

    private String jsonNumber(Long value) {
        return value == null ? "null" : value.toString();
    }
}
