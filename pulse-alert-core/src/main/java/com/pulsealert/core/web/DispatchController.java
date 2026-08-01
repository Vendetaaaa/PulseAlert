package com.pulsealert.core.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsealert.common.exception.TenantNotFoundException;
import com.pulsealert.core.domain.entity.Ambulance;
import com.pulsealert.core.domain.entity.Patient;
import com.pulsealert.core.domain.repository.AmbulanceRepository;
import com.pulsealert.core.domain.repository.PatientRepository;
import com.pulsealert.core.multitenancy.TenantContext;
import com.pulsealert.core.service.DispatchService;
import com.pulsealert.core.service.DispatchService.DispatchResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/dispatch")
public class DispatchController {

    private final DispatchService dispatchService;
    private final AmbulanceRepository ambulanceRepository;
    private final PatientRepository patientRepository;
    private final WebSocketAlertHandler webSocketAlertHandler;
    private final ObjectMapper objectMapper;

    public DispatchController(DispatchService dispatchService,
                               AmbulanceRepository ambulanceRepository,
                               PatientRepository patientRepository,
                               WebSocketAlertHandler webSocketAlertHandler,
                               ObjectMapper objectMapper) {
        this.dispatchService = dispatchService;
        this.ambulanceRepository = ambulanceRepository;
        this.patientRepository = patientRepository;
        this.webSocketAlertHandler = webSocketAlertHandler;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/{ambulanceId}/recalculate")
    public ResponseEntity<DispatchResponse> recalculate(@PathVariable UUID ambulanceId,
                                                          @Valid @RequestBody RecalculateRequest request) {
        String tenantId = requireTenantId();
        Patient patient = patientRepository.findById(request.patientId())
                .filter(p -> p.getTenantId().equals(tenantId))
                .orElseThrow(() -> new IllegalArgumentException("Patient not found for tenant: " + request.patientId()));

        DispatchResult result = dispatchService.dispatch(tenantId, ambulanceId, patient);
        broadcastDispatchUpdate(tenantId, result);
        return ResponseEntity.ok(toResponse(result));
    }

    @GetMapping("/active")
    public ResponseEntity<List<ActiveRouteView>> activeRoutes() {
        String tenantId = requireTenantId();
        List<Ambulance> activeAmbulances = ambulanceRepository.findByTenantIdAndStatus(
                tenantId, Ambulance.AmbulanceStatus.TRANSPORTING);
        List<ActiveRouteView> views = activeAmbulances.stream()
                .map(this::toActiveRouteView)
                .toList();
        return ResponseEntity.ok(views);
    }

    @PostMapping("/{ambulanceId}/override")
    public ResponseEntity<DispatchResponse> override(@PathVariable UUID ambulanceId,
                                                       @Valid @RequestBody OverrideRequest request) {
        String tenantId = requireTenantId();
        DispatchResult result = dispatchService.overrideDestination(tenantId, ambulanceId, request.hospitalId());
        broadcastDispatchUpdate(tenantId, result);
        return ResponseEntity.ok(toResponse(result));
    }

    private String requireTenantId() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new TenantNotFoundException("No tenant resolved for the current request");
        }
        return tenantId;
    }

    private void broadcastDispatchUpdate(String tenantId, DispatchResult result) {
        try {
            String payload = objectMapper.writeValueAsString(toResponse(result));
            webSocketAlertHandler.broadcastToTenant(tenantId, payload);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize dispatch update", ex);
        }
    }

    private ActiveRouteView toActiveRouteView(Ambulance ambulance) {
        return new ActiveRouteView(
                ambulance.getId(),
                ambulance.getAssignedPatientId(),
                ambulance.getAssignedHospitalId(),
                ambulance.getStatus().name(),
                ambulance.getLastTelemetryAt()
        );
    }

    private DispatchResponse toResponse(DispatchResult result) {
        return new DispatchResponse(result.hospitalId(), result.ambulanceId(), result.routeCost(), result.pathNodeIds(), Instant.now());
    }

    public record RecalculateRequest(@NotNull UUID patientId) {
    }

    public record OverrideRequest(@NotNull UUID hospitalId) {
    }

    public record ActiveRouteView(UUID ambulanceId, UUID patientId, UUID hospitalId, String status, Instant lastTelemetryAt) {
    }

    public record DispatchResponse(UUID hospitalId, UUID ambulanceId, double routeCost, List<String> pathNodeIds, Instant updatedAt) {
    }
}
