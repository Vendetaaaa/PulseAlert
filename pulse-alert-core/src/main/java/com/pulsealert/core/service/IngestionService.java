package com.pulsealert.core.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsealert.common.dto.LocationDto;
import com.pulsealert.common.dto.PatientVitalsDto;
import com.pulsealert.common.model.EmergencySeverity;
import com.pulsealert.common.model.PatientStatus;
import com.pulsealert.core.config.KafkaConfig;
import com.pulsealert.core.domain.entity.Patient;
import com.pulsealert.core.domain.repository.PatientRepository;
import com.pulsealert.core.multitenancy.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

@Service
public class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);
    private static final String TENANT_HEADER = "X-Tenant-ID";
    private static final Duration LOCATION_TTL = Duration.ofMinutes(5);
    private static final Duration VITALS_TTL = Duration.ofMinutes(15);

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final PatientRepository patientRepository;
    private final TriageService triageService;

    public IngestionService(KafkaTemplate<String, Object> kafkaTemplate,
                             StringRedisTemplate redisTemplate,
                             ObjectMapper objectMapper,
                             PatientRepository patientRepository,
                             TriageService triageService) {
        this.kafkaTemplate = kafkaTemplate;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.patientRepository = patientRepository;
        this.triageService = triageService;
    }

    public CompletableFuture<Void> publishAmbulanceLocation(String tenantId, LocationDto locationDto) {
        Message<LocationDto> message = MessageBuilder
                .withPayload(locationDto)
                .setHeader(KafkaHeaders.TOPIC, KafkaConfig.AMBULANCE_TELEMETRY_TOPIC)
                .setHeader(KafkaHeaders.KEY, locationDto.ambulanceId())
                .setHeader(TENANT_HEADER, tenantId)
                .build();

        return kafkaTemplate.send(message)
                .thenAccept(result -> log.info(
                        "Published ambulance telemetry tenant={} ambulanceId={} partition={} offset={}",
                        tenantId,
                        locationDto.ambulanceId(),
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset()))
                .exceptionally(ex -> {
                    log.error("Failed to publish ambulance telemetry tenant={} ambulanceId={}",
                            tenantId, locationDto.ambulanceId(), ex);
                    return null;
                });
    }

    public CompletableFuture<Void> publishPatientVitals(String tenantId, PatientVitalsDto patientVitalsDto) {
        Message<PatientVitalsDto> message = MessageBuilder
                .withPayload(patientVitalsDto)
                .setHeader(KafkaHeaders.TOPIC, KafkaConfig.PATIENT_VITALS_TOPIC)
                .setHeader(KafkaHeaders.KEY, patientVitalsDto.patientId())
                .setHeader(TENANT_HEADER, tenantId)
                .build();

        return kafkaTemplate.send(message)
                .thenAccept(result -> log.info(
                        "Published patient vitals tenant={} patientId={} partition={} offset={}",
                        tenantId,
                        patientVitalsDto.patientId(),
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset()))
                .exceptionally(ex -> {
                    log.error("Failed to publish patient vitals tenant={} patientId={}",
                            tenantId, patientVitalsDto.patientId(), ex);
                    return null;
                });
    }

    @KafkaListener(
            topics = KafkaConfig.AMBULANCE_TELEMETRY_TOPIC,
            groupId = "pulsealert-ingestion-telemetry",
            containerFactory = "kafkaListenerContainerFactory")
    public void consumeAmbulanceTelemetry(@Payload LocationDto locationDto,
                                           @Header(TENANT_HEADER) String tenantId) {
        try {
            TenantContext.setTenantId(tenantId);
            cacheAmbulanceLocation(tenantId, locationDto);
        } finally {
            TenantContext.clear();
        }
    }

    @KafkaListener(
            topics = KafkaConfig.PATIENT_VITALS_TOPIC,
            groupId = "pulsealert-ingestion-vitals",
            containerFactory = "kafkaListenerContainerFactory")
    public void consumePatientVitals(@Payload PatientVitalsDto patientVitalsDto,
                                      @Header(TENANT_HEADER) String tenantId) {
        try {
            TenantContext.setTenantId(tenantId);
            cachePatientVitals(tenantId, patientVitalsDto);
            applyTriageAndPersist(tenantId, patientVitalsDto);
        } finally {
            TenantContext.clear();
        }
    }

    private void applyTriageAndPersist(String tenantId, PatientVitalsDto patientVitalsDto) {
        EmergencySeverity severity = triageService.classifySeverity(patientVitalsDto);

        Patient patient = patientRepository
                .findByTenantIdAndExternalReferenceId(tenantId, patientVitalsDto.patientId())
                .orElseGet(() -> new Patient(tenantId, patientVitalsDto.patientId(), severity, PatientStatus.PENDING_PICKUP, null));

        patient.updateVitals(
                patientVitalsDto.heartRateBpm(),
                patientVitalsDto.systolicBp(),
                patientVitalsDto.diastolicBp(),
                patientVitalsDto.oxygenSaturationPct());
        patient.updateSeverity(severity);

        patientRepository.save(patient);
        log.info("Triage classification applied tenant={} patientRef={} severity={}",
                tenantId, patientVitalsDto.patientId(), severity);
    }

    private void cacheAmbulanceLocation(String tenantId, LocationDto locationDto) {
        String key = buildAmbulanceLocationKey(tenantId, locationDto.ambulanceId());
        try {
            String json = objectMapper.writeValueAsString(locationDto);
            redisTemplate.opsForValue().set(key, json, LOCATION_TTL);
        } catch (JsonProcessingException ex) {
            log.error("Failed to serialize location payload tenant={} ambulanceId={}",
                    tenantId, locationDto.ambulanceId(), ex);
        }
    }

    private void cachePatientVitals(String tenantId, PatientVitalsDto patientVitalsDto) {
        String key = buildPatientVitalsKey(tenantId, patientVitalsDto.patientId());
        try {
            String json = objectMapper.writeValueAsString(patientVitalsDto);
            redisTemplate.opsForValue().set(key, json, VITALS_TTL);
        } catch (JsonProcessingException ex) {
            log.error("Failed to serialize vitals payload tenant={} patientId={}",
                    tenantId, patientVitalsDto.patientId(), ex);
        }
    }

    private String buildAmbulanceLocationKey(String tenantId, String ambulanceId) {
        return "tenant:%s:ambulance:%s:location".formatted(tenantId, ambulanceId);
    }

    private String buildPatientVitalsKey(String tenantId, String patientId) {
        return "tenant:%s:patient:%s:vitals".formatted(tenantId, patientId);
    }
}
