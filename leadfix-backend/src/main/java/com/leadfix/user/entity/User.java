package com.leadfix.user.entity;

import com.leadfix.company.entity.Company;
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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false, length = 120)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private UserRole role;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(unique = true)
    private Long telegramUserId;

    private Long telegramChatId;

    private String telegramUsername;

    private String telegramFirstName;

    private String telegramLastName;

    @Column(length = 1024)
    private String telegramPhotoUrl;

    private Instant telegramLinkedAt;

    @Column(unique = true, length = 128)
    private String telegramInviteToken;

    private Instant telegramInviteCreatedAt;

    private Instant telegramInviteExpiresAt;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected User() {
    }

    public User(Company company, String email, String passwordHash, String fullName, UserRole role) {
        this.company = company;
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.role = role;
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

    public Long getId() {
        return id;
    }

    public Company getCompany() {
        return company;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public UserRole getRole() {
        return role;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Long getTelegramUserId() {
        return telegramUserId;
    }

    public Long getTelegramChatId() {
        return telegramChatId;
    }

    public String getTelegramUsername() {
        return telegramUsername;
    }

    public String getTelegramFirstName() {
        return telegramFirstName;
    }

    public String getTelegramLastName() {
        return telegramLastName;
    }

    public String getTelegramPhotoUrl() {
        return telegramPhotoUrl;
    }

    public Instant getTelegramLinkedAt() {
        return telegramLinkedAt;
    }

    public String getTelegramInviteToken() {
        return telegramInviteToken;
    }

    public Instant getTelegramInviteCreatedAt() {
        return telegramInviteCreatedAt;
    }

    public Instant getTelegramInviteExpiresAt() {
        return telegramInviteExpiresAt;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void setTelegramUsername(String telegramUsername) {
        this.telegramUsername = normalizeNullable(telegramUsername);
    }

    public void linkTelegram(
            Long telegramUserId,
            Long telegramChatId,
            String telegramUsername,
            String telegramFirstName,
            String telegramLastName,
            String telegramPhotoUrl
    ) {
        this.telegramUserId = telegramUserId;
        this.telegramChatId = telegramChatId;
        this.telegramUsername = normalizeNullable(telegramUsername);
        this.telegramFirstName = normalizeNullable(telegramFirstName);
        this.telegramLastName = normalizeNullable(telegramLastName);
        this.telegramPhotoUrl = normalizeNullable(telegramPhotoUrl);
        this.telegramLinkedAt = Instant.now();
        clearTelegramInvite();
    }

    public void unlinkTelegram() {
        this.telegramUserId = null;
        this.telegramChatId = null;
        this.telegramUsername = null;
        this.telegramFirstName = null;
        this.telegramLastName = null;
        this.telegramPhotoUrl = null;
        this.telegramLinkedAt = null;
    }

    public void prepareTelegramInvite(String token, Instant createdAt, Instant expiresAt) {
        this.telegramInviteToken = token;
        this.telegramInviteCreatedAt = createdAt;
        this.telegramInviteExpiresAt = expiresAt;
    }

    public void clearTelegramInvite() {
        this.telegramInviteToken = null;
        this.telegramInviteCreatedAt = null;
        this.telegramInviteExpiresAt = null;
    }

    public boolean hasPendingTelegramInvite(Instant now) {
        return telegramInviteToken != null
                && !telegramInviteToken.isBlank()
                && (telegramInviteExpiresAt == null || telegramInviteExpiresAt.isAfter(now));
    }

    private String normalizeNullable(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
