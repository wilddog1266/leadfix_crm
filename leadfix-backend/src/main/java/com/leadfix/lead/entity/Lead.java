package com.leadfix.lead.entity;

import com.leadfix.client.entity.Client;
import com.leadfix.company.entity.Company;
import com.leadfix.device.entity.Device;
import com.leadfix.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "leads")
public class Lead {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id")
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "device_id")
    private Device device;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to_user_id")
    private User assignedToUser;

    @OneToMany(mappedBy = "lead", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LeadAssignee> assignees = new ArrayList<>();

    @Column(nullable = false, length = 120)
    private String customerName;

    @Column(nullable = false, length = 30)
    private String customerPhone;

    @Column(nullable = false, length = 80)
    private String deviceType;

    @Column(length = 120)
    private String deviceModel;

    @Column(nullable = false, length = 2000)
    private String problemDescription;

    @Column(length = 80)
    private String source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private LeadStatus status = LeadStatus.NEW;

    private BigDecimal estimatedPrice;

    private BigDecimal finalPrice;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    private Instant completedAt;

    private Instant cancelledAt;

    @Column(nullable = false, unique = true, length = 64)
    private String publicStatusToken;

    @Column(length = 2000)
    private String diagnosis;

    @Column(length = 2000)
    private String workPerformed;

    @Column(length = 2000)
    private String technicianNotes;

    @Column(nullable = false)
    private boolean archived = false;

    private Instant archivedAt;

    protected Lead() {
    }

    public Lead(
            Company company,
            Client client,
            Device device,
            User assignedToUser,
            String customerName,
            String customerPhone,
            String deviceType,
            String deviceModel,
            String problemDescription,
            String source,
            BigDecimal estimatedPrice,
            BigDecimal finalPrice
    ) {
        this.company = company;
        update(client, device, assignedToUser, customerName, customerPhone, deviceType, deviceModel, problemDescription, source, estimatedPrice, finalPrice);
    }

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (publicStatusToken == null || publicStatusToken.isBlank()) {
            publicStatusToken = UUID.randomUUID().toString();
        }
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }

    public void update(
            Client client,
            Device device,
            User assignedToUser,
            String customerName,
            String customerPhone,
            String deviceType,
            String deviceModel,
            String problemDescription,
            String source,
            BigDecimal estimatedPrice,
            BigDecimal finalPrice
    ) {
        this.client = client;
        this.device = device;
        this.assignedToUser = assignedToUser;
        this.customerName = customerName.trim();
        this.customerPhone = customerPhone.trim();
        this.deviceType = deviceType.trim();
        this.deviceModel = normalizeNullable(deviceModel);
        this.problemDescription = problemDescription.trim();
        this.source = normalizeNullable(source);
        this.estimatedPrice = estimatedPrice;
        this.finalPrice = finalPrice;
    }

    public void replaceAssignees(List<User> users, User assignedByUser) {
        List<User> normalizedUsers = users == null ? List.of() : users;
        assignees.removeIf(assignment -> normalizedUsers.stream()
                .noneMatch(user -> user.getId().equals(assignment.getUser().getId())));
        normalizedUsers.stream()
                .filter(user -> assignees.stream()
                        .noneMatch(assignment -> assignment.getUser().getId().equals(user.getId())))
                .forEach(user -> assignees.add(new LeadAssignee(this, user, assignedByUser)));
        assignedToUser = normalizedUsers.isEmpty() ? null : normalizedUsers.getFirst();
    }

    public void changeStatus(LeadStatus status) {
        this.status = status;
        Instant now = Instant.now();
        completedAt = status == LeadStatus.COMPLETED ? now : null;
        cancelledAt = status == LeadStatus.CANCELLED ? now : null;
    }

    private String normalizeNullable(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    public Long getId() {
        return id;
    }

    public Company getCompany() {
        return company;
    }

    public Client getClient() {
        return client;
    }

    public Device getDevice() {
        return device;
    }

    public User getAssignedToUser() {
        return assignedToUser;
    }

    public List<LeadAssignee> getAssignees() {
        return Collections.unmodifiableList(assignees);
    }

    public List<User> getAssigneeUsers() {
        if (assignees.isEmpty()) {
            return assignedToUser == null ? List.of() : List.of(assignedToUser);
        }
        return assignees.stream().map(LeadAssignee::getUser).toList();
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public String getDeviceType() {
        return deviceType;
    }

    public String getDeviceModel() {
        return deviceModel;
    }

    public String getProblemDescription() {
        return problemDescription;
    }

    public String getSource() {
        return source;
    }

    public LeadStatus getStatus() {
        return status;
    }

    public BigDecimal getEstimatedPrice() {
        return estimatedPrice;
    }

    public BigDecimal getFinalPrice() {
        return finalPrice;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public String getPublicStatusToken() {
        return publicStatusToken;
    }

    public String getDiagnosis() {
        return diagnosis;
    }

    public String getWorkPerformed() {
        return workPerformed;
    }

    public String getTechnicianNotes() {
        return technicianNotes;
    }

    public void updateRepairDetails(String diagnosis, String workPerformed, String technicianNotes) {
        this.diagnosis = normalizeNullable(diagnosis);
        this.workPerformed = normalizeNullable(workPerformed);
        this.technicianNotes = normalizeNullable(technicianNotes);
    }

    public boolean isArchived() {
        return archived;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }
}
