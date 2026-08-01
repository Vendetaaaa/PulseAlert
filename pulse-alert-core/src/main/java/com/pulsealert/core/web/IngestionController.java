package com.pulsealert.core.web;

import com.pulsealert.common.dto.LocationDto;
import com.pulsealert.common.dto.PatientVitalsDto;
import com.pulsealert.common.exception.TenantNotFoundException;
import com.pulsealert.core.multitenancy.TenantContext;
import com.pulsealert.core.service.IngestionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ingest")
public class IngestionController {

    private final IngestionService ingestionService;

    public IngestionController(IngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping("/telemetry")
    public ResponseEntity<Void> ingestTelemetry(@Valid @RequestBody LocationDto locationDto) {
        ingestionService.publishAmbulanceLocation(requireTenantId(), locationDto);
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/vitals")
    public ResponseEntity<Void> ingestVitals(@Valid @RequestBody PatientVitalsDto patientVitalsDto) {
        ingestionService.publishPatientVitals(requireTenantId(), patientVitalsDto);
        return ResponseEntity.accepted().build();
    }

    private String requireTenantId() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new TenantNotFoundException("No tenant resolved for the current request");
        }
        return tenantId;
    }
}
