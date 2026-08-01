package com.pulsealert.core.domain.entity;

import com.pulsealert.common.exception.ERCapacityExceededException;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.locationtech.jts.geom.Point;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "hospitals")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Hospital {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String address;

    @Column(name = "total_beds", nullable = false)
    private Integer totalBeds;

    @Column(name = "available_beds", nullable = false)
    private Integer availableBeds;

    @Column(name = "er_wait_minutes", nullable = false)
    private Integer erWaitMinutes;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "hospital_specialists", joinColumns = @JoinColumn(name = "hospital_id"))
    @Column(name = "specialist")
    private List<String> availableSpecialists = new ArrayList<>();

    @Column(nullable = false)
    private Point location;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    public Hospital(String tenantId, String name, String address, Integer totalBeds,
                     Integer availableBeds, Integer erWaitMinutes, List<String> availableSpecialists,
                     Point location) {
        this.tenantId = tenantId;
        this.name = name;
        this.address = address;
        this.totalBeds = totalBeds;
        this.availableBeds = availableBeds;
        this.erWaitMinutes = erWaitMinutes;
        this.availableSpecialists = availableSpecialists != null ? availableSpecialists : new ArrayList<>();
        this.location = location;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public boolean hasCapacity() {
        return availableBeds != null && availableBeds > 0;
    }

    public void decrementAvailableBeds() {
        if (!hasCapacity()) {
            throw new ERCapacityExceededException("Hospital " + id + " has no available ER capacity");
        }
        this.availableBeds = this.availableBeds - 1;
    }

    public void releaseBed() {
        if (totalBeds != null && availableBeds != null && availableBeds < totalBeds) {
            this.availableBeds = this.availableBeds + 1;
        }
    }
}
