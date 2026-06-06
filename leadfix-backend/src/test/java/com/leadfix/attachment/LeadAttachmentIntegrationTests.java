package com.leadfix.attachment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leadfixattachments;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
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
        "app.file-storage.dir=target/test-uploads/attachments",
        "app.file-storage.max-size-mb=1",
        "app.file-storage.allowed-types=image/jpeg,image/png,image/webp,application/pdf",
        "spring.servlet.multipart.max-file-size=2MB",
        "spring.servlet.multipart.max-request-size=2MB"
})
@AutoConfigureMockMvc
class LeadAttachmentIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void uploadValidImage() throws Exception {
        String token = register("attachment-upload@example.com");
        long leadId = createLead(token, "Attachment Upload Lead", "+15556000001");

        mockMvc.perform(multipart("/api/leads/{leadId}/attachments", leadId)
                        .file(file("device.jpg", "image/jpeg", "jpeg-data"))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.leadId").value(leadId))
                .andExpect(jsonPath("$.data.originalFileName").value("device.jpg"))
                .andExpect(jsonPath("$.data.contentType").value("image/jpeg"))
                .andExpect(jsonPath("$.data.sizeBytes").value(9))
                .andExpect(jsonPath("$.data.uploadedByUserName").value("Attachment Owner"))
                .andExpect(jsonPath("$.data.storagePath").doesNotExist());
    }

    @Test
    void rejectInvalidContentType() throws Exception {
        String token = register("attachment-invalid-type@example.com");
        long leadId = createLead(token, "Invalid Type Lead", "+15556000002");

        mockMvc.perform(multipart("/api/leads/{leadId}/attachments", leadId)
                        .file(file("script.txt", "text/plain", "hello"))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void rejectOversizedFile() throws Exception {
        String token = register("attachment-oversized@example.com");
        long leadId = createLead(token, "Oversized Lead", "+15556000003");
        byte[] bytes = new byte[1024 * 1024 + 1];

        mockMvc.perform(multipart("/api/leads/{leadId}/attachments", leadId)
                        .file(new MockMultipartFile("file", "large.pdf", "application/pdf", bytes))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void listAttachments() throws Exception {
        String token = register("attachment-list@example.com");
        long leadId = createLead(token, "List Attachment Lead", "+15556000004");
        upload(token, leadId, "first.png", "image/png", "first");
        upload(token, leadId, "second.pdf", "application/pdf", "second");

        mockMvc.perform(get("/api/leads/{leadId}/attachments", leadId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].originalFileName").value("first.png"))
                .andExpect(jsonPath("$.data[1].originalFileName").value("second.pdf"));
    }

    @Test
    void downloadAttachment() throws Exception {
        String token = register("attachment-download@example.com");
        long leadId = createLead(token, "Download Attachment Lead", "+15556000005");
        long attachmentId = upload(token, leadId, "receipt.pdf", "application/pdf", "pdf-data");

        mockMvc.perform(get("/api/leads/{leadId}/attachments/{attachmentId}/download", leadId, attachmentId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"receipt.pdf\""))
                .andExpect(content().bytes("pdf-data".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void deleteAttachment() throws Exception {
        String token = register("attachment-delete@example.com");
        long leadId = createLead(token, "Delete Attachment Lead", "+15556000006");
        long attachmentId = upload(token, leadId, "temporary.webp", "image/webp", "webp-data");

        mockMvc.perform(delete("/api/leads/{leadId}/attachments/{attachmentId}", leadId, attachmentId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/leads/{leadId}/attachments", leadId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    void crossCompanyAccessReturnsNotFound() throws Exception {
        String firstToken = register("attachment-cross-a@example.com");
        String secondToken = register("attachment-cross-b@example.com");
        long foreignLeadId = createLead(firstToken, "Foreign Attachment Lead", "+15556000007");

        mockMvc.perform(get("/api/leads/{leadId}/attachments", foreignLeadId)
                        .header("Authorization", "Bearer " + secondToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void uploadAndDeleteCreateActivityRecords() throws Exception {
        String token = register("attachment-activity@example.com");
        long leadId = createLead(token, "Attachment Activity Lead", "+15556000008");
        long attachmentId = upload(token, leadId, "diagnostic.png", "image/png", "png-data");

        mockMvc.perform(get("/api/leads/{leadId}/activities", leadId)
                        .header("Authorization", "Bearer " + token)
                        .param("type", "ATTACHMENT_UPLOADED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].type").value("ATTACHMENT_UPLOADED"));

        mockMvc.perform(delete("/api/leads/{leadId}/attachments/{attachmentId}", leadId, attachmentId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/leads/{leadId}/activities", leadId)
                        .header("Authorization", "Bearer " + token)
                        .param("type", "ATTACHMENT_DELETED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].type").value("ATTACHMENT_DELETED"));
    }

    private long upload(String token, long leadId, String fileName, String contentType, String body) throws Exception {
        String response = mockMvc.perform(multipart("/api/leads/{leadId}/attachments", leadId)
                        .file(file(fileName, contentType, body))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response).get("data").get("id").asLong();
    }

    private MockMultipartFile file(String fileName, String contentType, String body) {
        return new MockMultipartFile("file", fileName, contentType, body.getBytes(StandardCharsets.UTF_8));
    }

    private long createLead(String token, String customerName, String customerPhone) throws Exception {
        String response = mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clientId": null,
                                  "assignedToUserId": null,
                                  "customerName": "%s",
                                  "customerPhone": "%s",
                                  "deviceType": "Phone",
                                  "deviceModel": "iPhone 13",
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
        return objectMapper.readTree(response).get("data").get("id").asLong();
    }

    private String register(String email) throws Exception {
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyName": "Attachment Test Company",
                                  "fullName": "Attachment Owner",
                                  "email": "%s",
                                  "password": "StrongPassword123"
                                }
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode data = objectMapper.readTree(response).get("data");
        return data.get("accessToken").asText();
    }
}
