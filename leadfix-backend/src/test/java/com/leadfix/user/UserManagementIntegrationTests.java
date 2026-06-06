package com.leadfix.user;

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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leadfixusers;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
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
class UserManagementIntegrationTests {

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
    void ownerCanListUsers() throws Exception {
        RegisteredOwner owner = registerOwner("owner-list-users@example.com");
        createUser(owner.user().getCompany(), "manager-list-users@example.com", UserRole.MANAGER);

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].passwordHash").doesNotExist());
    }

    @Test
    void ownerCanCreateManagerAndTechnician() throws Exception {
        RegisteredOwner owner = registerOwner("owner-create-users@example.com");

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userCreateJson("Mia Manager", "created-manager@example.com", "MANAGER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Mia Manager"))
                .andExpect(jsonPath("$.data.role").value("MANAGER"))
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userCreateJson("Tom Technician", "created-tech@example.com", "TECHNICIAN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("TECHNICIAN"));

        User manager = userRepository.findByEmailIgnoreCase("created-manager@example.com").orElseThrow();
        assertThat(passwordEncoder.matches("StrongPassword123", manager.getPasswordHash())).isTrue();
    }

    @Test
    void ownerCannotCreateOwner() throws Exception {
        RegisteredOwner owner = registerOwner("owner-cannot-create-owner@example.com");

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userCreateJson("Other Owner", "created-owner@example.com", "OWNER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void ownerCanUpdateUserAndChangeRoleAndDisable() throws Exception {
        RegisteredOwner owner = registerOwner("owner-update-users@example.com");
        long technicianId = createUser(owner.user().getCompany(), "update-tech@example.com", UserRole.TECHNICIAN).getId();

        mockMvc.perform(put("/api/users/{id}", technicianId)
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Updated Technician",
                                  "email": "updated-tech@example.com"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Updated Technician"))
                .andExpect(jsonPath("$.data.email").value("updated-tech@example.com"));

        mockMvc.perform(patch("/api/users/{id}/role", technicianId)
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role": "MANAGER"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("MANAGER"));

        mockMvc.perform(patch("/api/users/{id}/enabled", technicianId)
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "enabled": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false));
    }

    @Test
    void ownerCannotDisableOrDemoteSelf() throws Exception {
        RegisteredOwner owner = registerOwner("owner-self-safety@example.com");

        mockMvc.perform(patch("/api/users/{id}/enabled", owner.user().getId())
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "enabled": false
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        mockMvc.perform(patch("/api/users/{id}/role", owner.user().getId())
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role": "MANAGER"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void managerCannotCreateOrUpdateUsers() throws Exception {
        RegisteredOwner owner = registerOwner("manager-denied-owner@example.com");
        User manager = createUser(owner.user().getCompany(), "manager-denied@example.com", UserRole.MANAGER);
        String managerToken = jwtService.createAccessToken(manager);

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userCreateJson("Blocked Tech", "blocked-tech@example.com", "TECHNICIAN")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(put("/api/users/{id}", owner.user().getId())
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Blocked Update",
                                  "email": "blocked-update@example.com"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void technicianCannotAccessUsersEndpoint() throws Exception {
        RegisteredOwner owner = registerOwner("technician-users-owner@example.com");
        User technician = createUser(owner.user().getCompany(), "technician-users@example.com", UserRole.TECHNICIAN);

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + jwtService.createAccessToken(technician)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void ownerCanViewEmployeeAccessibleClientsAndLeads() throws Exception {
        RegisteredOwner owner = registerOwner("accessible-owner@example.com");
        User technician = createUser(owner.user().getCompany(), "accessible-tech@example.com", UserRole.TECHNICIAN);
        long accessibleClientId = createClient(owner.token(), "Accessible Client", "+15550101010");
        long otherClientId = createClient(owner.token(), "Other Client", "+15550101011");
        long accessibleLeadId = createLead(owner.token(), accessibleClientId, technician.getId(), "Accessible Client");
        createLead(owner.token(), otherClientId, null, "Other Client");

        mockMvc.perform(get("/api/users/{id}/accessible-clients", technician.getId())
                        .header("Authorization", "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].id").value(accessibleClientId));

        mockMvc.perform(get("/api/users/{id}/accessible-leads", technician.getId())
                        .header("Authorization", "Bearer " + owner.token())
                        .param("clientId", String.valueOf(accessibleClientId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].id").value(accessibleLeadId));
    }

    @Test
    void ownerAccessibleScopeIsCompanyWideForReminderSelectors() throws Exception {
        RegisteredOwner owner = registerOwner("accessible-owner-scope@example.com");
        long firstClientId = createClient(owner.token(), "Owner Scope Client A", "+15550101021");
        long secondClientId = createClient(owner.token(), "Owner Scope Client B", "+15550101022");
        long secondLeadId = createLead(owner.token(), secondClientId, null, "Owner Scope Lead B");

        mockMvc.perform(get("/api/users/{id}/accessible-clients", owner.user().getId())
                        .header("Authorization", "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(2)));

        mockMvc.perform(get("/api/users/{id}/accessible-leads", owner.user().getId())
                        .header("Authorization", "Bearer " + owner.token())
                        .param("clientId", String.valueOf(secondClientId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].id").value(secondLeadId));
    }

    @Test
    void technicianCanViewOnlyOwnAccessibleClientsAndLeads() throws Exception {
        RegisteredOwner owner = registerOwner("accessible-tech-owner@example.com");
        User technician = createUser(owner.user().getCompany(), "own-accessible-tech@example.com", UserRole.TECHNICIAN);
        User otherTechnician = createUser(owner.user().getCompany(), "other-accessible-tech@example.com", UserRole.TECHNICIAN);
        long clientId = createClient(owner.token(), "Own Accessible Client", "+15550102010");
        createLead(owner.token(), clientId, technician.getId(), "Own Accessible Client");

        mockMvc.perform(get("/api/users/{id}/accessible-clients", technician.getId())
                        .header("Authorization", "Bearer " + jwtService.createAccessToken(technician)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].id").value(clientId));

        mockMvc.perform(get("/api/users/{id}/accessible-clients", otherTechnician.getId())
                        .header("Authorization", "Bearer " + jwtService.createAccessToken(technician)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void technicianSeesClientOnceEvenWithMultipleAccessibleLeads() throws Exception {
        RegisteredOwner owner = registerOwner("dedup-owner@example.com");
        User technician = createUser(owner.user().getCompany(), "dedup-tech@example.com", UserRole.TECHNICIAN);
        long clientId = createClient(owner.token(), "Dedup Client", "+15550200001");
        createLead(owner.token(), clientId, technician.getId(), "Dedup Request 1");
        createLead(owner.token(), clientId, technician.getId(), "Dedup Request 2");

        mockMvc.perform(get("/api/users/{id}/accessible-clients", technician.getId())
                        .header("Authorization", "Bearer " + jwtService.createAccessToken(technician)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].id").value(clientId));
    }

    @Test
    void accessibleClientsSearchFiltersByName() throws Exception {
        RegisteredOwner owner = registerOwner("search-name-owner@example.com");
        User technician = createUser(owner.user().getCompany(), "search-name-tech@example.com", UserRole.TECHNICIAN);
        long targetClientId = createClient(owner.token(), "Alice Wonderland", "+15550300001");
        long otherClientId = createClient(owner.token(), "Bob Builder", "+15550300002");
        createLead(owner.token(), targetClientId, technician.getId(), "Target Lead");
        createLead(owner.token(), otherClientId, technician.getId(), "Other Lead");

        mockMvc.perform(get("/api/users/{id}/accessible-clients", technician.getId())
                        .header("Authorization", "Bearer " + jwtService.createAccessToken(technician))
                        .param("search", "alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].id").value(targetClientId));
    }

    @Test
    void accessibleClientsAreSortedAlphabetically() throws Exception {
        RegisteredOwner owner = registerOwner("sort-owner@example.com");
        User technician = createUser(owner.user().getCompany(), "sort-tech@example.com", UserRole.TECHNICIAN);
        long bravoClientId = createClient(owner.token(), "Bravo Client", "+15550400001");
        long alphaClientId = createClient(owner.token(), "Alpha Client", "+15550400002");
        createLead(owner.token(), bravoClientId, technician.getId(), "Bravo Lead");
        createLead(owner.token(), alphaClientId, technician.getId(), "Alpha Lead");

        mockMvc.perform(get("/api/users/{id}/accessible-clients", technician.getId())
                        .header("Authorization", "Bearer " + jwtService.createAccessToken(technician)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(2)))
                .andExpect(jsonPath("$.data.content[0].id").value(alphaClientId))
                .andExpect(jsonPath("$.data.content[1].id").value(bravoClientId));
    }

    @Test
    void crossCompanyAccessibleEmployeeScopeReturnsNotFound() throws Exception {
        RegisteredOwner firstOwner = registerOwner("accessible-cross-a@example.com");
        RegisteredOwner secondOwner = registerOwner("accessible-cross-b@example.com");
        long foreignUserId = createUser(firstOwner.user().getCompany(), "accessible-foreign@example.com", UserRole.TECHNICIAN).getId();

        mockMvc.perform(get("/api/users/{id}/accessible-clients", foreignUserId)
                        .header("Authorization", "Bearer " + secondOwner.token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void disabledUserCannotLogin() throws Exception {
        RegisteredOwner owner = registerOwner("disable-login-owner@example.com");
        long technicianId = createUser(owner.user().getCompany(), "disabled-login@example.com", UserRole.TECHNICIAN).getId();

        mockMvc.perform(patch("/api/users/{id}/enabled", technicianId)
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "enabled": false
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "disabled-login@example.com",
                                  "password": "StrongPassword123"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void duplicateEmailRejected() throws Exception {
        RegisteredOwner owner = registerOwner("duplicate-user-owner@example.com");
        createUser(owner.user().getCompany(), "duplicate-user@example.com", UserRole.TECHNICIAN);

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userCreateJson("Duplicate User", "DUPLICATE-user@example.com", "TECHNICIAN")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    void crossCompanyUserAccessReturnsNotFound() throws Exception {
        RegisteredOwner firstOwner = registerOwner("cross-user-owner-a@example.com");
        RegisteredOwner secondOwner = registerOwner("cross-user-owner-b@example.com");
        long foreignUserId = createUser(firstOwner.user().getCompany(), "foreign-user@example.com", UserRole.TECHNICIAN).getId();

        mockMvc.perform(put("/api/users/{id}", foreignUserId)
                        .header("Authorization", "Bearer " + secondOwner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Foreign Update",
                                  "email": "foreign-update@example.com"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void ownerCanGenerateTelegramInviteForSameCompanyUser() throws Exception {
        RegisteredOwner owner = registerOwner("telegram-invite-owner-users@example.com");
        long technicianId = createUser(owner.user().getCompany(), "telegram-invite-tech@example.com", UserRole.TECHNICIAN).getId();

        mockMvc.perform(post("/api/users/{id}/telegram-invite", technicianId)
                        .header("Authorization", "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(technicianId))
                .andExpect(jsonPath("$.data.inviteLink").value(org.hamcrest.Matchers.startsWith("https://t.me/test_leadfix_bot?startapp=link_")));

        User updated = userRepository.findById(technicianId).orElseThrow();
        assertThat(updated.getTelegramInviteToken()).isNotBlank();
        assertThat(updated.getTelegramInviteExpiresAt()).isNotNull();
    }

    @Test
    void nonOwnerCannotGenerateTelegramInvite() throws Exception {
        RegisteredOwner owner = registerOwner("telegram-invite-manager-owner@example.com");
        User manager = createUser(owner.user().getCompany(), "telegram-invite-manager@example.com", UserRole.MANAGER);
        User technician = createUser(owner.user().getCompany(), "telegram-invite-manager-tech@example.com", UserRole.TECHNICIAN);

        mockMvc.perform(post("/api/users/{id}/telegram-invite", technician.getId())
                        .header("Authorization", "Bearer " + jwtService.createAccessToken(manager)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void crossCompanyTelegramInviteGenerationReturnsNotFound() throws Exception {
        RegisteredOwner firstOwner = registerOwner("telegram-invite-cross-a@example.com");
        RegisteredOwner secondOwner = registerOwner("telegram-invite-cross-b@example.com");
        long foreignUserId = createUser(firstOwner.user().getCompany(), "telegram-invite-foreign@example.com", UserRole.TECHNICIAN).getId();

        mockMvc.perform(post("/api/users/{id}/telegram-invite", foreignUserId)
                        .header("Authorization", "Bearer " + secondOwner.token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    private RegisteredOwner registerOwner(String email) throws Exception {
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyName": "User Management Test Company",
                                  "fullName": "Owner User",
                                  "email": "%s",
                                  "password": "StrongPassword123"
                                }
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode data = objectMapper.readTree(body).get("data");
        return new RegisteredOwner(
                userRepository.findByEmailIgnoreCase(email).orElseThrow(),
                data.get("accessToken").asText()
        );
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

    private String userCreateJson(String fullName, String email, String role) {
        return """
                {
                  "fullName": "%s",
                  "email": "%s",
                  "password": "StrongPassword123",
                  "role": "%s"
                }
                """.formatted(fullName, email, role);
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

    private long createLead(String token, Long clientId, Long assignedToUserId, String customerName) throws Exception {
        String body = mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clientId": %s,
                                  "assignedToUserId": %s,
                                  "customerName": "%s",
                                  "customerPhone": "+15550999000",
                                  "deviceType": "Phone",
                                  "deviceModel": "Demo",
                                  "problemDescription": "Repair request",
                                  "source": "Website",
                                  "estimatedPrice": null,
                                  "finalPrice": null
                                }
                                """.formatted(jsonNumber(clientId), jsonNumber(assignedToUserId), customerName)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(body).get("data").get("id").asLong();
    }

    private String jsonNumber(Long value) {
        return value == null ? "null" : value.toString();
    }

    private record RegisteredOwner(User user, String token) {
    }
}
