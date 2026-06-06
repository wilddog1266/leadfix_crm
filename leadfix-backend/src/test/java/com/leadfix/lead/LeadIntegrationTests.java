package com.leadfix.lead;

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
        "spring.datasource.url=jdbc:h2:mem:leadfixleads;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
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
class LeadIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void createLeadWithoutClient() throws Exception {
        String token = register("lead-without-client@example.com");

        mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leadJson(null, null, "Alice Customer", "+15551000001", "Phone", "iPhone 13", "Broken screen", "Website", "100.00", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.clientId").doesNotExist())
                .andExpect(jsonPath("$.data.status").value("NEW"));
    }

    @Test
    void createLeadWithClientFromSameCompany() throws Exception {
        String token = register("lead-with-client@example.com");
        long clientId = createClient(token, "Same Company Client", "+15551000002");

        mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leadJson(clientId, null, "Same Company Client", "+15551000002", "Laptop", "ThinkPad", "No power", "Walk-in", "150.00", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.clientId").value(clientId))
                .andExpect(jsonPath("$.data.customerName").value("Same Company Client"));
    }

    @Test
    void assignedLeadResponseIncludesUserDisplayFields() throws Exception {
        String ownerEmail = "lead-assignee-owner@example.com";
        String token = register(ownerEmail);
        User owner = userRepository.findByEmailIgnoreCase(ownerEmail).orElseThrow();
        User technician = createUser(owner, "lead-assignee-tech@example.com", "Lead Tech", UserRole.TECHNICIAN);

        mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leadJson(null, technician.getId(), "Assigned Customer", "+15551000029", "Phone", "Pixel", "Camera issue", "Walk-in", "180.00", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assignedToUserId").value(technician.getId()))
                .andExpect(jsonPath("$.data.assignedToUserName").value("Lead Tech"))
                .andExpect(jsonPath("$.data.assignedToUserEmail").value("lead-assignee-tech@example.com"))
                .andExpect(jsonPath("$.data.assignedToUserRole").value("TECHNICIAN"));
    }

    @Test
    void ownerCanAssignLeadToMultipleEmployees() throws Exception {
        String ownerEmail = "lead-multi-assignee-owner@example.com";
        String token = register(ownerEmail);
        User owner = userRepository.findByEmailIgnoreCase(ownerEmail).orElseThrow();
        User firstTechnician = createUser(owner, "lead-multi-a@example.com", "Lead Multi A", UserRole.TECHNICIAN);
        User secondTechnician = createUser(owner, "lead-multi-b@example.com", "Lead Multi B", UserRole.TECHNICIAN);

        mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clientId": null,
                                  "assignedToUserId": %d,
                                  "assigneeIds": [%d, %d],
                                  "customerName": "Multi Customer",
                                  "customerPhone": "+15551000092",
                                  "deviceType": "Phone",
                                  "deviceModel": "Pixel",
                                  "problemDescription": "Shared repair",
                                  "source": "Walk-in",
                                  "estimatedPrice": null,
                                  "finalPrice": null
                                }
                                """.formatted(firstTechnician.getId(), firstTechnician.getId(), secondTechnician.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assignedToUserId").value(firstTechnician.getId()))
                .andExpect(jsonPath("$.data.assignees", hasSize(2)))
                .andExpect(jsonPath("$.data.assignees[1].id").value(secondTechnician.getId()));
    }

    @Test
    void createLeadWithClientFromAnotherCompanyReturnsNotFound() throws Exception {
        String firstToken = register("lead-client-owner-a@example.com");
        String secondToken = register("lead-client-owner-b@example.com");
        long foreignClientId = createClient(firstToken, "Foreign Client", "+15551000003");

        mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + secondToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leadJson(foreignClientId, null, "Foreign Client", "+15551000003", "Phone", null, "Battery issue", "Website", null, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void listLeadsRequiresAuth() throws Exception {
        mockMvc.perform(get("/api/leads"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void listReturnsOnlyCurrentCompanyLeads() throws Exception {
        String firstToken = register("lead-tenant-a@example.com");
        String secondToken = register("lead-tenant-b@example.com");
        createLead(firstToken, null, "Tenant A Lead", "+15551000004", "Phone");
        createLead(secondToken, null, "Tenant B Lead", "+15551000005", "Tablet");

        mockMvc.perform(get("/api/leads")
                        .header("Authorization", "Bearer " + firstToken)
                        .param("page", "0")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].customerName").value("Tenant A Lead"))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void getLeadById() throws Exception {
        String token = register("get-lead@example.com");
        long leadId = createLead(token, null, "Get Lead", "+15551000006", "Console").get("id").asLong();

        mockMvc.perform(get("/api/leads/{id}", leadId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(leadId))
                .andExpect(jsonPath("$.data.customerName").value("Get Lead"));
    }

    @Test
    void publicStatusTokenGeneratedOnLeadCreate() throws Exception {
        String token = register("public-token-generated@example.com");
        long leadId = createLead(token, null, "Public Token Lead", "+15551000024", "Phone").get("id").asLong();

        mockMvc.perform(get("/api/leads/{id}/public-link", leadId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.path").isNotEmpty());
    }

    @Test
    void publicStatusEndpointWorksWithoutAuth() throws Exception {
        String token = register("public-status@example.com");
        long leadId = createLead(token, null, "Public Status Customer", "+15551000025", "Phone").get("id").asLong();
        String publicToken = getPublicStatusToken(token, leadId);

        mockMvc.perform(get("/api/public/repair-status/{token}", publicToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.customerName").value("Public Status Customer"))
                .andExpect(jsonPath("$.data.deviceType").value("Phone"))
                .andExpect(jsonPath("$.data.status").value("NEW"));
    }

    @Test
    void invalidPublicStatusTokenReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/public/repair-status/{token}", "not-a-real-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void publicStatusResponseDoesNotExposeInternalFields() throws Exception {
        String token = register("public-safe-fields@example.com");
        long leadId = createLead(token, null, "Safe Public Customer", "+15551000026", "Tablet").get("id").asLong();
        String publicToken = getPublicStatusToken(token, leadId);

        mockMvc.perform(get("/api/public/repair-status/{token}", publicToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").doesNotExist())
                .andExpect(jsonPath("$.data.companyId").doesNotExist())
                .andExpect(jsonPath("$.data.clientId").doesNotExist())
                .andExpect(jsonPath("$.data.assignedToUserId").doesNotExist())
                .andExpect(jsonPath("$.data.customerPhone").doesNotExist())
                .andExpect(jsonPath("$.data.problemDescription").doesNotExist())
                .andExpect(jsonPath("$.data.estimatedPrice").doesNotExist())
                .andExpect(jsonPath("$.data.finalPrice").doesNotExist())
                .andExpect(jsonPath("$.data.publicStatusToken").doesNotExist());
    }

    @Test
    void publicStatusTokensAreUnique() throws Exception {
        String token = register("public-token-unique@example.com");
        long firstLeadId = createLead(token, null, "First Public Lead", "+15551000027", "Phone").get("id").asLong();
        long secondLeadId = createLead(token, null, "Second Public Lead", "+15551000028", "Laptop").get("id").asLong();

        String firstPublicToken = getPublicStatusToken(token, firstLeadId);
        String secondPublicToken = getPublicStatusToken(token, secondLeadId);

        org.assertj.core.api.Assertions.assertThat(firstPublicToken)
                .isNotBlank()
                .isNotEqualTo(secondPublicToken);
    }

    @Test
    void updateLead() throws Exception {
        String token = register("update-lead@example.com");
        long leadId = createLead(token, null, "Old Lead", "+15551000007", "Phone").get("id").asLong();

        mockMvc.perform(put("/api/leads/{id}", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leadJson(null, null, "Updated Lead", "+15551000077", "Laptop", "MacBook Pro", "Keyboard replacement", "Referral", "200.00", "250.00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.customerName").value("Updated Lead"))
                .andExpect(jsonPath("$.data.deviceModel").value("MacBook Pro"))
                .andExpect(jsonPath("$.data.finalPrice").value(250.00))
                .andExpect(jsonPath("$.data.effectivePrice").value(250.00));
    }

    @Test
    void effectivePriceFallsBackToEstimatedPrice() throws Exception {
        String token = register("effective-price-estimated@example.com");

        mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leadJson(null, null, "Estimated Effective", "+15551000035", "Phone", "iPhone 13", "Screen repair", "Website", "180.00", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.estimatedPrice").value(180.00))
                .andExpect(jsonPath("$.data.finalPrice").doesNotExist())
                .andExpect(jsonPath("$.data.effectivePrice").value(180.00));
    }

    @Test
    void effectivePriceUsesFinalPriceWhenPresent() throws Exception {
        String token = register("effective-price-final@example.com");

        mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leadJson(null, null, "Final Effective", "+15551000036", "Phone", "iPhone 13", "Screen repair", "Website", "180.00", "220.00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.estimatedPrice").value(180.00))
                .andExpect(jsonPath("$.data.finalPrice").value(220.00))
                .andExpect(jsonPath("$.data.effectivePrice").value(220.00));
    }

    @Test
    void patchStatusToCompletedSetsCompletedAt() throws Exception {
        String token = register("complete-lead@example.com");
        long leadId = createLead(token, null, "Complete Lead", "+15551000008", "Phone").get("id").asLong();

        mockMvc.perform(patch("/api/leads/{id}/status", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusJson("COMPLETED")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.completedAt").isNotEmpty())
                .andExpect(jsonPath("$.data.cancelledAt").doesNotExist());
    }

    @Test
    void patchStatusAwayFromCompletedClearsCompletedAt() throws Exception {
        String token = register("reopen-lead@example.com");
        long leadId = createLead(token, null, "Reopen Lead", "+15551000009", "Phone").get("id").asLong();
        updateStatus(token, leadId, "COMPLETED");

        mockMvc.perform(patch("/api/leads/{id}/status", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusJson("IN_PROGRESS")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.completedAt").doesNotExist());
    }

    @Test
    void patchStatusToCancelledSetsCancelledAt() throws Exception {
        String token = register("cancel-lead@example.com");
        long leadId = createLead(token, null, "Cancel Lead", "+15551000010", "Phone").get("id").asLong();

        mockMvc.perform(patch("/api/leads/{id}/status", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusJson("CANCELLED")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancelledAt").isNotEmpty())
                .andExpect(jsonPath("$.data.completedAt").doesNotExist());
    }

    @Test
    void searchByCustomerNameOrPhone() throws Exception {
        String token = register("search-lead@example.com");
        createLead(token, null, "Search Target", "+15551000011", "Phone");
        createLead(token, null, "Another Customer", "+15551000012", "Laptop");

        mockMvc.perform(get("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .param("search", "target"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].customerName").value("Search Target"));

        mockMvc.perform(get("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .param("search", "0012"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].customerPhone").value("+15551000012"));
    }

    @Test
    void filterByStatus() throws Exception {
        String token = register("status-filter-lead@example.com");
        long readyLeadId = createLead(token, null, "Ready Lead", "+15551000013", "Phone").get("id").asLong();
        createLead(token, null, "New Lead", "+15551000014", "Laptop");
        updateStatus(token, readyLeadId, "READY");

        mockMvc.perform(get("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .param("status", "READY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].status").value("READY"));
    }

    @Test
    void filterBySource() throws Exception {
        String token = register("source-filter-lead@example.com");
        createLead(token, null, "Website Lead", "+15551000019", "Phone", "Website");
        createLead(token, null, "Referral Lead", "+15551000020", "Laptop", "Referral");

        mockMvc.perform(get("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .param("source", "website"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].source").value("Website"));
    }

    @Test
    void combinedFilters() throws Exception {
        String token = register("combined-filter-lead@example.com");
        long matchingLeadId = createLead(token, null, "Combined Target", "+15551000021", "Phone", "Website").get("id").asLong();
        createLead(token, null, "Combined Target", "+15551000022", "Phone", "Referral");
        createLead(token, null, "Other Lead", "+15551000023", "Laptop", "Website");
        updateStatus(token, matchingLeadId, "READY");

        mockMvc.perform(get("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .param("search", "combined")
                        .param("source", "website")
                        .param("status", "READY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].id").value(matchingLeadId))
                .andExpect(jsonPath("$.data.content[0].source").value("Website"))
                .andExpect(jsonPath("$.data.content[0].status").value("READY"));
    }

    @Test
    void filterByClientId() throws Exception {
        String token = register("client-filter-lead@example.com");
        long clientId = createClient(token, "Client Filter", "+15551000015");
        createLead(token, clientId, "Client Lead", "+15551000015", "Phone");
        createLead(token, null, "No Client Lead", "+15551000016", "Laptop");

        mockMvc.perform(get("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .param("clientId", String.valueOf(clientId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].clientId").value(clientId));
    }

    @Test
    void crossCompanyAccessReturnsNotFound() throws Exception {
        String firstToken = register("lead-cross-a@example.com");
        String secondToken = register("lead-cross-b@example.com");
        long foreignLeadId = createLead(firstToken, null, "Foreign Lead", "+15551000017", "Phone").get("id").asLong();

        mockMvc.perform(get("/api/leads/{id}", foreignLeadId)
                        .header("Authorization", "Bearer " + secondToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void deleteLead() throws Exception {
        String token = register("delete-lead@example.com");
        long leadId = createLead(token, null, "Delete Lead", "+15551000018", "Phone").get("id").asLong();

        mockMvc.perform(delete("/api/leads/{id}", leadId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/leads/{id}", leadId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    private JsonNode createLead(String token, Long clientId, String customerName, String customerPhone, String deviceType) throws Exception {
        return createLead(token, clientId, customerName, customerPhone, deviceType, "Website");
    }

    private JsonNode createLead(String token, Long clientId, String customerName, String customerPhone, String deviceType, String source) throws Exception {
        String body = mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leadJson(clientId, null, customerName, customerPhone, deviceType, null, "Repair request", source, null, null)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(body).get("data");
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
                                  "companyName": "Lead Test Company",
                                  "fullName": "Lead Owner",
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

    private String getPublicStatusToken(String token, long leadId) throws Exception {
        String body = mockMvc.perform(get("/api/leads/{id}/public-link", leadId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(body).get("data").get("token").asText();
    }

    private void updateStatus(String token, long leadId, String status) throws Exception {
        mockMvc.perform(patch("/api/leads/{id}/status", leadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusJson(status)))
                .andExpect(status().isOk());
    }

    private String leadJson(
            Long clientId,
            Long assignedToUserId,
            String customerName,
            String customerPhone,
            String deviceType,
            String deviceModel,
            String problemDescription,
            String source,
            String estimatedPrice,
            String finalPrice
    ) {
        return """
                {
                  "clientId": %s,
                  "assignedToUserId": %s,
                  "customerName": "%s",
                  "customerPhone": "%s",
                  "deviceType": "%s",
                  "deviceModel": %s,
                  "problemDescription": "%s",
                  "source": %s,
                  "estimatedPrice": %s,
                  "finalPrice": %s
                }
                """.formatted(
                jsonNumber(clientId),
                jsonNumber(assignedToUserId),
                customerName,
                customerPhone,
                deviceType,
                jsonString(deviceModel),
                problemDescription,
                jsonString(source),
                estimatedPrice == null ? "null" : estimatedPrice,
                finalPrice == null ? "null" : finalPrice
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

    @Test
    void createLeadWithClientAndManualDeviceAutoCreatesDevice() throws Exception {
        String token = register("device-auto-create@example.com");
        long clientId = createClient(token, "Auto Device Client", "+15551010001");

        String body = mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leadJson(clientId, null, "Auto Device Client", "+15551010001",
                                "Smartphone", "iPhone 15", "Broken screen", "Walk-in", null, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deviceId").isNumber())
                .andReturn().getResponse().getContentAsString();

        long deviceId = objectMapper.readTree(body).get("data").get("deviceId").asLong();

        // Second lead with same type+model must reuse the same device
        mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leadJson(clientId, null, "Auto Device Client", "+15551010001",
                                "Smartphone", "iPhone 15", "Camera broken", "Walk-in", null, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deviceId").value(deviceId));
    }

    @Test
    void createLeadWithoutClientDoesNotAutoCreateDevice() throws Exception {
        String token = register("device-no-client@example.com");

        mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leadJson(null, null, "No Client", "+15551010002",
                                "Smartphone", "Galaxy S24", "Issue", "Walk-in", null, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deviceId").doesNotExist());
    }

    @Test
    void createLeadWithExplicitDeviceIdLinksWithoutCreatingNew() throws Exception {
        String token = register("device-explicit-link@example.com");
        long clientId = createClient(token, "Explicit Device Client", "+15551010003");

        // Create a device first via the devices API
        String deviceBody = mockMvc.perform(post("/api/clients/{clientId}/devices", clientId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"Laptop","brand":"Dell","model":"XPS 15","serialNumber":null,"imei":null,"color":null,"notes":null}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long deviceId = objectMapper.readTree(deviceBody).get("data").get("id").asLong();

        // Create lead referencing that device explicitly
        mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clientId": %d,
                                  "deviceId": %d,
                                  "customerName": "Explicit Device Client",
                                  "customerPhone": "+15551010003",
                                  "deviceType": "Laptop",
                                  "deviceModel": "XPS 15",
                                  "problemDescription": "Battery issue",
                                  "source": "Walk-in"
                                }
                                """.formatted(clientId, deviceId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deviceId").value(deviceId));
    }

    @Test
    void crossCompanyDeviceLinkingBlocked() throws Exception {
        String tokenA = register("device-cross-a@example.com");
        String tokenB = register("device-cross-b@example.com");
        long clientA = createClient(tokenA, "Company A Client", "+15551010004");

        // Create device via devices API under Company A
        String deviceBody = mockMvc.perform(post("/api/clients/{clientId}/devices", clientA)
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"Phone","brand":null,"model":null,"serialNumber":null,"imei":null,"color":null,"notes":null}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long foreignDeviceId = objectMapper.readTree(deviceBody).get("data").get("id").asLong();

        // Company B tries to use Company A's device — must be rejected
        mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clientId": null,
                                  "deviceId": %d,
                                  "customerName": "Attacker",
                                  "customerPhone": "+15551010005",
                                  "deviceType": "Phone",
                                  "problemDescription": "Cross-company test"
                                }
                                """.formatted(foreignDeviceId)))
                .andExpect(status().isNotFound());
    }

    private String statusJson(String status) {
        return """
                {
                  "status": "%s"
                }
                """.formatted(status);
    }

    private String jsonNumber(Long value) {
        return value == null ? "null" : value.toString();
    }

    private String jsonString(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }
}
