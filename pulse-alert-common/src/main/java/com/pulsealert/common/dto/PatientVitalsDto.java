package com.pulsealert.common.dto;

import com.pulsealert.common.model.EmergencySeverity;
import com.pulsealert.common.model.PatientStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record PatientVitalsDto(
        @NotBlank String patientId,
        @NotNull @Min(0) @Max(300) Integer heartRateBpm,
        @Min(0) @Max(300) Integer systolicBp,
        @Min(0) @Max(300) Integer diastolicBp,
        @Min(0) @Max(100) Integer oxygenSaturationPct,
        @Min(0) @Max(120) Integer respiratoryRateBpm,
        Double temperatureCelsius,
        @NotNull EmergencySeverity severity,
        PatientStatus status,
        @NotNull Instant recordedAt
) {
}
