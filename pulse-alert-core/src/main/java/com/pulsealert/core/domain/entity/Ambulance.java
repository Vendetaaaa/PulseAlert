package com.pulsealert.core.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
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
import java.util.UUID;

@Entity
@Table(name = "ambulances")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Ambulance {

    public enum AmbulanceStatus {
        AVAILABLE,
        EN_ROUTE_TO_PATIENT,
        TRANSPORTING,
        AT_HOSPITAL,
        OUT_OF_SERVICE
    }

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    @Column(name = "call_sign", nullable = false)
    private String callSign;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AmbulanceStatus status;

    @Column(name = "current_location")
    private Point currentLocation;

    @Column(name = "assigned_patient_id")
    private UUID assignedPatientId;

    @Column(name = "assigned_hospital_id")
    private UUID assignedHospitalId;

    @Column(name = "last_telemetry_at")
    private Instant lastTelemetryAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    public Ambulance(String tenantId, String callSign) {
        this.tenantId = tenantId;
        this.callSign = callSign;
        this.status = AmbulanceStatus.AVAILABLE;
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

    public void updateLocation(Point location, Instant telemetryAt) {
        this.currentLocation = location;
        this.lastTelemetryAt = telemetryAt;
    }

    public void assignToPatientAndHospital(UUID patientId, UUID hospitalId) {
        this.assignedPatientId = patientId;
        this.assignedHospitalId = hospitalId;
        this.status = AmbulanceStatus.TRANSPORTING;
    }

    public void releaseAssignment() {
        this.assignedPatientId = null;
        this.assignedHospitalId = null;
        this.status = AmbulanceStatus.AVAILABLE;
    }
}
