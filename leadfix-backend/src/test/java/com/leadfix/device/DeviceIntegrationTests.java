package com.leadfix.device;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leadfix.common.security.JwtService;
import com.leadfix.company.entity.Company;
import com.leadfix.company.repository.CompanyRepository;
import com.leadfix.client.entity.Client;
import com.leadfix.client.repository.ClientRepository;
import com.leadfix.device.entity.Device;
import com.leadfix.device.repository.DeviceRepository;
import com.leadfix.lead.entity.Lead;
import com.leadfix.lead.entity.LeadAssignee;
import com.leadfix.lead.repository.LeadRepository;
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

import java.util.concurrent.atomic.AtomicLong;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leadfixdevices;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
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
class DeviceIntegrationTests {

    private static final AtomicLong COUNTER = new AtomicLong();

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired CompanyRepository companyRepository;
    @Autowired ClientRepository clientRepository;
    @Autowired DeviceRepository deviceRepository;
    @Autowired LeadRepository leadRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtService jwtService;

    @Test
    void ownerCanCreateAndListDevices() throws Exception {
        TestData data = createData();

        String body = mockMvc.perform(post("/api/clients/{clientId}/devices", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "category": "Smartphone",
                                  "brand": "Apple",
                                  "model": "iPhone 15",
                                  "serialNumber": "SN123ABC",
                                  "imei": "123456789012345",
                                  "color": "Midnight",
                                  "notes": "Cracked screen"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.brand").value("Apple"))
                .andExpect(jsonPath("$.data.model").value("iPhone 15"))
                .andExpect(jsonPath("$.data.displayName").value("Apple iPhone 15"))
                .andExpect(jsonPath("$.data.repairCount").value(0))
                .andReturn().getResponse().getContentAsString();

        long deviceId = objectMapper.readTree(body).get("data").get("id").asLong();

        mockMvc.perform(get("/api/clients/{clientId}/devices", data.client().getId())
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].id").value(deviceId));
    }

    @Test
    void ownerCanUpdateDevice() throws Exception {
        TestData data = createData();
        long deviceId = createDevice(data.client(), data.company(), "Apple", "iPhone 14");

        mockMvc.perform(put("/api/devices/{deviceId}", deviceId)
                        .header("Authorization", "Bearer " + data.ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "brand": "Apple",
                                  "model": "iPhone 14 Pro",
                                  "color": "Gold"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.model").value("iPhone 14 Pro"))
                .andExpect(jsonPath("$.data.color").value("Gold"));
    }

    @Test
    void ownerCanDeleteDevice() throws Exception {
        TestData data = createData();
        long deviceId = createDevice(data.client(), data.company(), "Samsung", "Galaxy S24");

        mockMvc.perform(delete("/api/devices/{deviceId}", deviceId)
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/devices/{deviceId}", deviceId)
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    void repairHistoryShowsLinkedLeads() throws Exception {
        TestData data = createData();
        long deviceId = createDevice(data.client(), data.company(), "Apple", "MacBook Pro");

        // Create leads linked to this device
        Device device = deviceRepository.findById(deviceId).orElseThrow();
        createLeadWithDevice(data.company(), data.client(), data.owner(), device, "Screen crack");
        createLeadWithDevice(data.company(), data.client(), data.owner(), device, "Battery issue");
        // Create a lead NOT linked to device
        createLeadWithDevice(data.company(), data.client(), data.owner(), null, "Keyboard stuck");

        mockMvc.perform(get("/api/devices/{deviceId}/repair-history", deviceId)
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)));
    }

    @Test
    void repairCountUpdatesWhenLeadsLinked() throws Exception {
        TestData data = createData();
        long deviceId = createDevice(data.client(), data.company(), "Google", "Pixel 8");

        Device device = deviceRepository.findById(deviceId).orElseThrow();
        createLeadWithDevice(data.company(), data.client(), data.owner(), device, "Problem 1");
        createLeadWithDevice(data.company(), data.client(), data.owner(), device, "Problem 2");

        mockMvc.perform(get("/api/devices/{deviceId}", deviceId)
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.repairCount").value(2));
    }

    @Test
    void crossCompanyDeviceAccessReturnsNotFound() throws Exception {
        TestData dataA = createData();
        TestData dataB = createData();
        long deviceId = createDevice(dataA.client(), dataA.company(), "Apple", "iPad");

        mockMvc.perform(get("/api/devices/{deviceId}", deviceId)
                        .header("Authorization", "Bearer " + dataB.ownerToken()))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/devices/{deviceId}", deviceId)
                        .header("Authorization", "Bearer " + dataB.ownerToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    void technicianCanSeeDeviceWithAccessibleLead() throws Exception {
        TestData data = createData();
        User technician = userRepository.save(new User(data.company(), "tech-device@example.com", "hash", "Tech Device", UserRole.TECHNICIAN));
        long deviceId = createDevice(data.client(), data.company(), "Apple", "iPhone 13");

        Device device = deviceRepository.findById(deviceId).orElseThrow();
        Lead lead = createLeadWithDevice(data.company(), data.client(), technician, device, "Glass crack");
        addAssignee(lead, technician, data.owner());

        String techToken = jwtService.createAccessToken(technician);

        mockMvc.perform(get("/api/devices/{deviceId}", deviceId)
                        .header("Authorization", "Bearer " + techToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(deviceId));

        mockMvc.perform(get("/api/devices/{deviceId}/repair-history", deviceId)
                        .header("Authorization", "Bearer " + techToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)));
    }

    @Test
    void technicianCannotSeeDeviceWithoutAccessibleLead() throws Exception {
        TestData data = createData();
        User technician = userRepository.save(new User(data.company(), "tech-noaccess@example.com", "hash", "Tech NoAccess", UserRole.TECHNICIAN));
        long deviceId = createDevice(data.client(), data.company(), "Apple", "iPhone 12");
        // No lead assigned to this technician for this device

        String techToken = jwtService.createAccessToken(technician);

        mockMvc.perform(get("/api/devices/{deviceId}", deviceId)
                        .header("Authorization", "Bearer " + techToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void technicianCannotCreateOrDeleteDevice() throws Exception {
        TestData data = createData();
        User technician = userRepository.save(new User(data.company(), "tech-readonly@example.com", "hash", "Tech ReadOnly", UserRole.TECHNICIAN));
        String techToken = jwtService.createAccessToken(technician);

        mockMvc.perform(post("/api/clients/{clientId}/devices", data.client().getId())
                        .header("Authorization", "Bearer " + techToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "brand": "Apple",
                                  "model": "iPhone"
                                }
                                """))
                .andExpect(status().isForbidden());

        long deviceId = createDevice(data.client(), data.company(), "Apple", "Watch");
        mockMvc.perform(delete("/api/devices/{deviceId}", deviceId)
                        .header("Authorization", "Bearer " + techToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void leadCanBeLinkedToDevice() throws Exception {
        TestData data = createData();
        long deviceId = createDevice(data.client(), data.company(), "Sony", "Xperia 1");

        String body = mockMvc.perform(post("/api/leads")
                        .header("Authorization", "Bearer " + data.ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clientId": %d,
                                  "deviceId": %d,
                                  "customerName": "Sony Customer",
                                  "customerPhone": "+15551234567",
                                  "deviceType": "Sony Xperia 1",
                                  "problemDescription": "Screen cracked badly",
                                  "source": "Walk-in"
                                }
                                """.formatted(data.client().getId(), deviceId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deviceId").value(deviceId))
                .andReturn().getResponse().getContentAsString();

        long leadId = objectMapper.readTree(body).get("data").get("id").asLong();

        // repair history should include this lead
        mockMvc.perform(get("/api/devices/{deviceId}/repair-history", deviceId)
                        .header("Authorization", "Bearer " + data.ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].id").value(leadId));
    }

    // --- helpers ---

    private long createDevice(Client client, Company company, String brand, String model) {
        Device device = deviceRepository.save(new Device(company, client, null, brand, model, null, null, null, null));
        return device.getId();
    }

    private Lead createLeadWithDevice(Company company, Client client, User assignedTo, Device device, String problem) {
        long n = COUNTER.incrementAndGet();
        Lead lead = new Lead(company, client, device, assignedTo, "Customer " + n, "+1555000" + n,
                "Phone", null, problem, null, null, null);
        return leadRepository.save(lead);
    }

    private void addAssignee(Lead lead, User user, User assignedBy) {
        lead.replaceAssignees(java.util.List.of(user), assignedBy);
        leadRepository.save(lead);
    }

    private TestData createData() {
        long id = COUNTER.incrementAndGet();
        Company company = companyRepository.save(new Company("DeviceCo " + id));
        User owner = userRepository.save(new User(company, "owner-" + id + "@device.test", "hash", "Owner " + id, UserRole.OWNER));
        Client client = clientRepository.save(new Client(company, "Client " + id, "+1555" + id, null, null, null));
        return new TestData(company, owner, client, jwtService.createAccessToken(owner));
    }

    private record TestData(Company company, User owner, Client client, String ownerToken) {}
}
