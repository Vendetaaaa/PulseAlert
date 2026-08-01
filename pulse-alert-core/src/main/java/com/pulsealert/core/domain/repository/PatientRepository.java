package com.pulsealert.core.domain.repository;

import com.pulsealert.core.domain.entity.Patient;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PatientRepository extends JpaRepository<Patient, UUID> {

    List<Patient> findByTenantId(String tenantId);

    List<Patient> findByTenantIdAndAssignedHospitalIdIsNotNull(String tenantId);

    Optional<Patient> findByTenantIdAndExternalReferenceId(String tenantId, String externalReferenceId);
}
