package com.leadfix.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leadfixclients;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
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
class ClientIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void createClientSuccess() throws Exception {
        String token = register("create-client@example.com");

        mockMvc.perform(post("/api/clients")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clientJson("Alice Customer", "+15550001001", "alice@example.com", "Website", "Screen replacement")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.fullName").value("Alice Customer"))
                .andExpect(jsonPath("$.data.phone").value("+15550001001"));
    }

    @Test
    void listClientsRequiresAuth() throws Exception {
        mockMvc.perform(get("/api/clients"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void listReturnsOnlyCurrentCompanyClients() throws Exception {
        String firstToken = register("tenant-a@example.com");
        String secondToken = register("tenant-b@example.com");

        createClient(firstToken, "Tenant A Client", "+15550001002");
        createClient(secondToken, "Tenant B Client", "+15550001003");

        mockMvc.perform(get("/api/clients")
                        .header("Authorization", "Bearer " + firstToken)
                        .param("page", "0")
                        .param("size", "20")
                        .param("sort", "createdAt,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].fullName").value("Tenant A Client"))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void getClientById() throws Exception {
        String token = register("get-client@example.com");
        long clientId = createClient(token, "Gettable Client", "+15550001004").get("id").asLong();

        mockMvc.perform(get("/api/clients/{id}", clientId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(clientId))
                .andExpect(jsonPath("$.data.fullName").value("Gettable Client"));
    }

    @Test
    void updateClient() throws Exception {
        String token = register("update-client@example.com");
        long clientId = createClient(token, "Old Client", "+15550001005").get("id").asLong();

        mockMvc.perform(put("/api/clients/{id}", clientId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clientJson("Updated Client", "+15550001055", "updated@example.com", "Referral", "Updated note")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.fullName").value("Updated Client"))
                .andExpect(jsonPath("$.data.phone").value("+15550001055"))
                .andExpect(jsonPath("$.data.source").value("Referral"));
    }

    @Test
    void archiveClient() throws Exception {
        String token = register("archive-client@example.com");
        long clientId = createClient(token, "Archive Client", "+15550001006").get("id").asLong();

        mockMvc.perform(post("/api/clients/{id}/archive", clientId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.archived").value(true));

        // client still accessible by id but absent from list
        mockMvc.perform(get("/api/clients/{id}", clientId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.archived").value(true));

        mockMvc.perform(post("/api/clients/{id}/restore", clientId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.archived").value(false));
    }

    @Test
    void searchByNameOrPhone() throws Exception {
        String token = register("search-client@example.com");
        createClient(token, "Phone Repair Target", "+15550001007");
        createClient(token, "Laptop Service", "+15550001008");

        mockMvc.perform(get("/api/clients")
                        .header("Authorization", "Bearer " + token)
                        .param("search", "target"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].fullName").value("Phone Repair Target"));

        mockMvc.perform(get("/api/clients")
                        .header("Authorization", "Bearer " + token)
                        .param("search", "1008"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].phone").value("+15550001008"));
    }

    @Test
    void accessToAnotherCompanyClientReturnsNotFound() throws Exception {
        String firstToken = register("owner-a@example.com");
        String secondToken = register("owner-b@example.com");
        long foreignClientId = createClient(firstToken, "Foreign Client", "+15550001009").get("id").asLong();

        mockMvc.perform(get("/api/clients/{id}", foreignClientId)
                        .header("Authorization", "Bearer " + secondToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    private JsonNode createClient(String token, String fullName, String phone) throws Exception {
        String body = mockMvc.perform(post("/api/clients")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clientJson(fullName, phone, null, "Walk-in", null)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(body).get("data");
    }

    private String register(String email) throws Exception {
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyName": "Client Test Company",
                                  "fullName": "Client Owner",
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

    private String clientJson(String fullName, String phone, String email, String source, String notes) {
        return """
                {
                  "fullName": "%s",
                  "phone": "%s",
                  "email": %s,
                  "source": %s,
                  "notes": %s
                }
                """.formatted(
                fullName,
                phone,
                jsonString(email),
                jsonString(source),
                jsonString(notes)
        );
    }

    private String jsonString(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }
}
