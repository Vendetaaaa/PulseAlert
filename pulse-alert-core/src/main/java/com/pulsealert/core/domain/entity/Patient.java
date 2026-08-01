package com.pulsealert.core.domain.entity;

import com.pulsealert.common.model.EmergencySeverity;
import com.pulsealert.common.model.PatientStatus;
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
@Table(name = "patients")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Patient {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    @Column(name = "external_reference_id")
    private String externalReferenceId;

    @Column(name = "ambulance_id")
    private UUID ambulanceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EmergencySeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PatientStatus status;

    @Column(name = "current_location")
    private Point currentLocation;

    @Column(name = "assigned_hospital_id")
    private UUID assignedHospitalId;

    @Column(name = "heart_rate_bpm")
    private Integer heartRateBpm;

    @Column(name = "systolic_bp")
    private Integer systolicBp;

    @Column(name = "diastolic_bp")
    private Integer diastolicBp;

    @Column(name = "oxygen_saturation_pct")
    private Integer oxygenSaturationPct;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    public Patient(String tenantId, String externalReferenceId, EmergencySeverity severity,
                   PatientStatus status, Point currentLocation) {
        this.tenantId = tenantId;
        this.externalReferenceId = externalReferenceId;
        this.severity = severity;
        this.status = status;
        this.currentLocation = currentLocation;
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

    public void assignHospital(UUID hospitalId) {
        this.assignedHospitalId = hospitalId;
        this.status = PatientStatus.EN_ROUTE;
    }

    public void updateVitals(Integer heartRateBpm, Integer systolicBp, Integer diastolicBp, Integer oxygenSaturationPct) {
        this.heartRateBpm = heartRateBpm;
        this.systolicBp = systolicBp;
        this.diastolicBp = diastolicBp;
        this.oxygenSaturationPct = oxygenSaturationPct;
    }

    public void updateSeverity(EmergencySeverity severity) {
        this.severity = severity;
    }
}
