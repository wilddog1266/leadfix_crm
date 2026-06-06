package com.leadfix.reminder.entity;

import com.leadfix.company.entity.Company;
import com.leadfix.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(
        name = "reminder_assignees",
        uniqueConstraints = @UniqueConstraint(name = "uk_reminder_assignee_user", columnNames = {"reminder_id", "user_id"})
)
public class ReminderAssignee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reminder_id", nullable = false)
    private Reminder reminder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(nullable = false)
    private Instant assignedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assigned_by_user_id", nullable = false)
    private User assignedByUser;

    protected ReminderAssignee() {
    }

    public ReminderAssignee(Reminder reminder, User user, User assignedByUser) {
        this.reminder = reminder;
        this.user = user;
        this.company = reminder.getCompany();
        this.assignedByUser = assignedByUser;
    }

    @PrePersist
    void prePersist() {
        assignedAt = assignedAt == null ? Instant.now() : assignedAt;
    }

    public User getUser() {
        return user;
    }
}
