package com.pulsealert.core.service;

import com.pulsealert.common.dto.PatientVitalsDto;
import com.pulsealert.common.model.EmergencySeverity;
import org.springframework.stereotype.Service;

@Service
public class TriageService {

    public EmergencySeverity classifySeverity(PatientVitalsDto vitals) {
        int heartRate = vitals.heartRateBpm() != null ? vitals.heartRateBpm() : 0;
        int oxygenSaturation = vitals.oxygenSaturationPct() != null ? vitals.oxygenSaturationPct() : 100;
        int systolic = vitals.systolicBp() != null ? vitals.systolicBp() : 120;
        int respiratoryRate = vitals.respiratoryRateBpm() != null ? vitals.respiratoryRateBpm() : 16;

        if (oxygenSaturation < 85 || systolic < 80 || heartRate > 150 || heartRate < 40 || respiratoryRate > 30) {
            return EmergencySeverity.CRITICAL;
        }
        if (oxygenSaturation < 90 || systolic < 90 || heartRate > 130 || respiratoryRate > 24) {
            return EmergencySeverity.HIGH;
        }
        if (oxygenSaturation < 94 || systolic < 100 || heartRate > 110) {
            return EmergencySeverity.MODERATE;
        }
        if (oxygenSaturation < 97 || heartRate > 100) {
            return EmergencySeverity.LOW;
        }
        return EmergencySeverity.ROUTINE;
    }

    public double recommendedSearchRadiusMeters(EmergencySeverity severity) {
        return switch (severity) {
            case CRITICAL -> 50_000.0;
            case HIGH -> 35_000.0;
            case MODERATE -> 25_000.0;
            case LOW, ROUTINE -> 15_000.0;
        };
    }
}
