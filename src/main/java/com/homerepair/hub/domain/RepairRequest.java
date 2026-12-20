package com.homerepair.hub.domain;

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
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "repair_requests")
public class RepairRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private User customer;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ServiceCategory category;

    @Column(nullable = false, length = 120)
    private String area;

    @Column(name = "exact_address", nullable = false, length = 300)
    private String exactAddress;

    @Column(name = "preferred_date", nullable = false)
    private LocalDate preferredDate;

    @Column(name = "photo_storage_key", length = 255)
    private String photoStorageKey;

    @Column(name = "photo_original_name", length = 255)
    private String photoOriginalName;

    @Column(name = "photo_content_type", length = 100)
    private String photoContentType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RequestStatus status = RequestStatus.OPEN;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected RepairRequest() {
    }

    public RepairRequest(
            User customer,
            String title,
            String description,
            ServiceCategory category,
            String area,
            String exactAddress,
            LocalDate preferredDate
    ) {
        this.customer = customer;
        this.title = title.trim();
        this.description = description.trim();
        this.category = category;
        this.area = area.trim();
        this.exactAddress = exactAddress.trim();
        this.preferredDate = preferredDate;
        this.status = RequestStatus.OPEN;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void attachPhoto(String storageKey, String originalName, String contentType) {
        this.photoStorageKey = storageKey;
        this.photoOriginalName = originalName;
        this.photoContentType = contentType;
    }

    public void markBooked() {
        this.status = RequestStatus.BOOKED;
    }

    public void markCancelled() {
        this.status = RequestStatus.CANCELLED;
    }

    public boolean hasPhoto() {
        return photoStorageKey != null && !photoStorageKey.isBlank();
    }

    public Long getId() {
        return id;
    }

    public User getCustomer() {
        return customer;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public ServiceCategory getCategory() {
        return category;
    }

    public String getArea() {
        return area;
    }

    public String getExactAddress() {
        return exactAddress;
    }

    public LocalDate getPreferredDate() {
        return preferredDate;
    }

    public String getPhotoStorageKey() {
        return photoStorageKey;
    }

    public String getPhotoOriginalName() {
        return photoOriginalName;
    }

    public String getPhotoContentType() {
        return photoContentType;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
