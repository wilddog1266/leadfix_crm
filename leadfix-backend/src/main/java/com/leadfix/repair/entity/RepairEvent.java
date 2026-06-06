package com.leadfix.repair.entity;

import com.leadfix.company.entity.Company;
import com.leadfix.lead.entity.Lead;
import com.leadfix.user.entity.User;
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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "repair_events")
public class RepairEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lead_id", nullable = false)
    private Lead lead;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private RepairEventType type;

    @Column(length = 2000)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_user_id")
    private User actorUser;

    @Column(nullable = false)
    private Instant createdAt;

    protected RepairEvent() {
    }

    public RepairEvent(Company company, Lead lead, RepairEventType type, String description, User actorUser) {
        this.company = company;
        this.lead = lead;
        this.type = type;
        this.description = description;
        this.actorUser = actorUser;
    }

    @PrePersist
    void prePersist() {
        createdAt = Instant.now();
    }

    public void updateDescription(String description) {
        this.description = description;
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

    public RepairEventType getType() {
        return type;
    }

    public String getDescription() {
        return description;
    }

    public User getActorUser() {
        return actorUser;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
