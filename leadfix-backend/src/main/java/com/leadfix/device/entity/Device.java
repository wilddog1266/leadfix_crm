package com.leadfix.device.entity;

import com.leadfix.client.entity.Client;
import com.leadfix.company.entity.Company;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "devices")
public class Device {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @Column(length = 80)
    private String category;

    @Column(length = 80)
    private String brand;

    @Column(length = 120)
    private String model;

    @Column(name = "serial_number", length = 120)
    private String serialNumber;

    @Column(length = 30)
    private String imei;

    @Column(length = 40)
    private String color;

    @Column(length = 2000)
    private String notes;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected Device() {
    }

    public Device(Company company, Client client, String category, String brand, String model,
                  String serialNumber, String imei, String color, String notes) {
        this.company = company;
        this.client = client;
        update(category, brand, model, serialNumber, imei, color, notes);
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

    public void update(String category, String brand, String model,
                       String serialNumber, String imei, String color, String notes) {
        this.category = normalize(category);
        this.brand = normalize(brand);
        this.model = normalize(model);
        this.serialNumber = normalize(serialNumber);
        this.imei = normalize(imei);
        this.color = normalize(color);
        this.notes = normalize(notes);
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    public String displayName() {
        if (brand != null && model != null) {
            return brand + " " + model;
        }
        if (brand != null) {
            return brand;
        }
        if (model != null) {
            return model;
        }
        if (category != null) {
            return category;
        }
        return "Device #" + id;
    }

    public Long getId() { return id; }
    public Company getCompany() { return company; }
    public Client getClient() { return client; }
    public String getCategory() { return category; }
    public String getBrand() { return brand; }
    public String getModel() { return model; }
    public String getSerialNumber() { return serialNumber; }
    public String getImei() { return imei; }
    public String getColor() { return color; }
    public String getNotes() { return notes; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
