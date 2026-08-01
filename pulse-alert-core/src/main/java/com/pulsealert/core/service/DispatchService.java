package com.pulsealert.core.service;

import com.pulsealert.common.exception.ERCapacityExceededException;
import com.pulsealert.core.domain.entity.Ambulance;
import com.pulsealert.core.domain.entity.Hospital;
import com.pulsealert.core.domain.entity.Patient;
import com.pulsealert.core.domain.repository.AmbulanceRepository;
import com.pulsealert.core.domain.repository.HospitalRepository;
import com.pulsealert.core.domain.repository.PatientRepository;
import com.pulsealert.core.routing.DijkstraRoutingEngine;
import com.pulsealert.core.routing.DijkstraRoutingEngine.RouteResult;
import com.pulsealert.core.routing.RouteCalculator;
import com.pulsealert.core.routing.TrafficEstimationService;
import org.locationtech.jts.geom.Point;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class DispatchService {

    private static final Logger log = LoggerFactory.getLogger(DispatchService.class);
    private static final double INITIAL_SEARCH_RADIUS_METERS = 25_000.0;
    private static final double MAX_SEARCH_RADIUS_METERS = 150_000.0;
    private static final double RADIUS_EXPANSION_FACTOR = 2.0;

    private final HospitalRepository hospitalRepository;
    private final AmbulanceRepository ambulanceRepository;
    private final PatientRepository patientRepository;
    private final DijkstraRoutingEngine routingEngine;
    private final RouteCalculator routeCalculator;
    private final TrafficEstimationService trafficEstimationService;

    public DispatchService(HospitalRepository hospitalRepository,
                            AmbulanceRepository ambulanceRepository,
                            PatientRepository patientRepository,
                            DijkstraRoutingEngine routingEngine,
                            RouteCalculator routeCalculator,
                            TrafficEstimationService trafficEstimationService) {
        this.hospitalRepository = hospitalRepository;
        this.ambulanceRepository = ambulanceRepository;
        this.patientRepository = patientRepository;
        this.routingEngine = routingEngine;
        this.routeCalculator = routeCalculator;
        this.trafficEstimationService = trafficEstimationService;
    }

    @Transactional
    public DispatchResult dispatch(String tenantId, UUID ambulanceId, Patient patient) {
        Ambulance ambulance = ambulanceRepository.findById(ambulanceId)
                .orElseThrow(() -> new IllegalArgumentException("Ambulance not found: " + ambulanceId));

        Point originLocation = patient.getCurrentLocation() != null
                ? patient.getCurrentLocation()
                : ambulance.getCurrentLocation();

        if (originLocation == null) {
            throw new IllegalArgumentException("No location available for patient or ambulance " + ambulanceId);
        }

        var severity = patient.getSeverity();
        double searchRadius = INITIAL_SEARCH_RADIUS_METERS;
        RouteResult routeResult = null;

        while (searchRadius <= MAX_SEARCH_RADIUS_METERS) {
            String originWkt = RouteCalculator.toWkt(originLocation);
            List<Hospital> candidates = hospitalRepository.findAvailableHospitalsNear(tenantId, originWkt, searchRadius);

            if (!candidates.isEmpty()) {
                try {
                    Map<String, Double> trafficDelayMinutesByHospitalId = buildTrafficDelayMap(originLocation, candidates);
                    routeResult = routingEngine.findOptimalHospital(originLocation, candidates, severity, trafficDelayMinutesByHospitalId);
                    break;
                } catch (ERCapacityExceededException ex) {
                    log.warn("No reachable capacity within radius={} tenant={}, expanding search", searchRadius, tenantId);
                }
            }
            searchRadius *= RADIUS_EXPANSION_FACTOR;
        }

        if (routeResult == null) {
            throw new ERCapacityExceededException(
                    "No hospital with available ER capacity found for tenant=" + tenantId + " within max search radius");
        }

        Hospital selectedHospital = routeResult.selectedHospital();
        selectedHospital.decrementAvailableBeds();
        hospitalRepository.save(selectedHospital);

        ambulance.assignToPatientAndHospital(patient.getId(), selectedHospital.getId());
        ambulanceRepository.save(ambulance);

        patient.assignHospital(selectedHospital.getId());

        return new DispatchResult(selectedHospital.getId(), ambulance.getId(), routeResult.totalCost(), routeResult.pathNodeIds());
    }

    private Map<String, Double> buildTrafficDelayMap(Point origin, List<Hospital> candidates) {
        LocalTime now = LocalTime.now();
        Map<String, Double> delays = new HashMap<>();
        for (Hospital candidate : candidates) {
            double distanceMeters = routeCalculator.distanceMeters(origin, candidate.getLocation());
            double delayMinutes = trafficEstimationService.estimateDelayMinutes(distanceMeters, now);
            delays.put(candidate.getId().toString(), delayMinutes);
        }
        return delays;
    }

    @Transactional
    public DispatchResult overrideDestination(String tenantId, UUID ambulanceId, UUID targetHospitalId) {
        Ambulance ambulance = ambulanceRepository.findById(ambulanceId)
                .filter(a -> a.getTenantId().equals(tenantId))
                .orElseThrow(() -> new IllegalArgumentException("Ambulance not found for tenant: " + ambulanceId));

        Hospital targetHospital = hospitalRepository.findById(targetHospitalId)
                .filter(h -> h.getTenantId().equals(tenantId))
                .orElseThrow(() -> new IllegalArgumentException("Hospital not found for tenant: " + targetHospitalId));

        if (!targetHospital.hasCapacity()) {
            throw new ERCapacityExceededException("Target hospital " + targetHospital.getId() + " has no available capacity");
        }

        UUID previousHospitalId = ambulance.getAssignedHospitalId();
        if (previousHospitalId != null) {
            hospitalRepository.findById(previousHospitalId).ifPresent(previous -> {
                previous.releaseBed();
                hospitalRepository.save(previous);
            });
        }

        targetHospital.decrementAvailableBeds();
        hospitalRepository.save(targetHospital);

        UUID patientId = ambulance.getAssignedPatientId();
        ambulance.assignToPatientAndHospital(patientId, targetHospital.getId());
        ambulanceRepository.save(ambulance);

        if (patientId != null) {
            patientRepository.findById(patientId).ifPresent(patient -> {
                patient.assignHospital(targetHospital.getId());
                patientRepository.save(patient);
            });
        }

        return new DispatchResult(targetHospital.getId(), ambulance.getId(), 0.0, List.of("MANUAL_OVERRIDE"));
    }

    public record DispatchResult(UUID hospitalId, UUID ambulanceId, double routeCost, List<String> pathNodeIds) {
    }
}
