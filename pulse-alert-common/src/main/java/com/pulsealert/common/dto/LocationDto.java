package com.pulsealert.common.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;

public record LocationDto(
        @NotBlank String ambulanceId,
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude,
        @PositiveOrZero Double speedKph,
        @DecimalMin("0.0") @DecimalMax("360.0") Double headingDegrees,
        @PositiveOrZero Double accuracyMeters,
        @NotNull Instant recordedAt
) {
}
