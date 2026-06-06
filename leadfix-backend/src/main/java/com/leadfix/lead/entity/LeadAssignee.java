package com.leadfix.lead.entity;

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
        name = "lead_assignees",
        uniqueConstraints = @UniqueConstraint(name = "uk_lead_assignee_user", columnNames = {"lead_id", "user_id"})
)
public class LeadAssignee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lead_id", nullable = false)
    private Lead lead;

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

    protected LeadAssignee() {
    }

    public LeadAssignee(Lead lead, User user, User assignedByUser) {
        this.lead = lead;
        this.user = user;
        this.company = lead.getCompany();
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
