package com.leadfix.reminder.entity;

import com.leadfix.client.entity.Client;
import com.leadfix.company.entity.Company;
import com.leadfix.lead.entity.Lead;
import com.leadfix.user.entity.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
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
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "reminders")
public class Reminder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lead_id")
    private Lead lead;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id")
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to_user_id")
    private User assignedToUser;

    @OneToMany(mappedBy = "reminder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ReminderAssignee> assignees = new ArrayList<>();

    @Column(nullable = false, length = 160)
    private String title;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false)
    private Instant dueAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ReminderStatus status = ReminderStatus.OPEN;

    private Instant completedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_user_id", nullable = false)
    private User createdByUser;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    private Instant notificationSentAt;

    @Column(length = 500)
    private String notificationError;

    @Column(nullable = false)
    private int notificationAttempts;

    @Column(nullable = false)
    private boolean archived = false;

    private Instant archivedAt;

    protected Reminder() {
    }

    public Reminder(
            Company company,
            Lead lead,
            Client client,
            User assignedToUser,
            String title,
            String description,
            Instant dueAt,
            User createdByUser
    ) {
        this.company = company;
        this.createdByUser = createdByUser;
        update(lead, client, assignedToUser, title, description, dueAt);
    }

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }

    public void update(Lead lead, Client client, User assignedToUser, String title, String description, Instant dueAt) {
        this.lead = lead;
        this.client = client;
        this.assignedToUser = assignedToUser;
        this.title = title.trim();
        this.description = normalizeNullable(description);
        this.dueAt = dueAt;
    }

    public void replaceAssignees(List<User> users, User assignedByUser) {
        List<User> normalizedUsers = users == null ? List.of() : users;
        assignees.removeIf(assignment -> normalizedUsers.stream()
                .noneMatch(user -> user.getId().equals(assignment.getUser().getId())));
        normalizedUsers.stream()
                .filter(user -> assignees.stream()
                        .noneMatch(assignment -> assignment.getUser().getId().equals(user.getId())))
                .forEach(user -> assignees.add(new ReminderAssignee(this, user, assignedByUser)));
        assignedToUser = normalizedUsers.isEmpty() ? null : normalizedUsers.getFirst();
    }

    public void changeStatus(ReminderStatus status) {
        this.status = status;
        if (status == ReminderStatus.COMPLETED) {
            completedAt = Instant.now();
        } else if (status == ReminderStatus.OPEN) {
            completedAt = null;
        }
    }

    public void markNotificationSent(Instant sentAt) {
        notificationSentAt = sentAt;
        notificationError = null;
        notificationAttempts++;
    }

    public void markNotificationFailed(String error) {
        notificationAttempts++;
        notificationError = trimNotificationError(error);
    }

    private String trimNotificationError(String error) {
        if (error == null || error.isBlank()) {
            return "Notification failed";
        }
        String normalized = error.trim();
        return normalized.length() > 500 ? normalized.substring(0, 500) : normalized;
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

    public Lead getLead() {
        return lead;
    }

    public Client getClient() {
        return client;
    }

    public User getAssignedToUser() {
        return assignedToUser;
    }

    public List<ReminderAssignee> getAssignees() {
        return Collections.unmodifiableList(assignees);
    }

    public List<User> getAssigneeUsers() {
        if (assignees.isEmpty()) {
            return assignedToUser == null ? List.of() : List.of(assignedToUser);
        }
        return assignees.stream().map(ReminderAssignee::getUser).toList();
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Instant getDueAt() {
        return dueAt;
    }

    public ReminderStatus getStatus() {
        return status;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public User getCreatedByUser() {
        return createdByUser;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getNotificationSentAt() {
        return notificationSentAt;
    }

    public String getNotificationError() {
        return notificationError;
    }

    public int getNotificationAttempts() {
        return notificationAttempts;
    }

    public boolean isArchived() {
        return archived;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }
}
