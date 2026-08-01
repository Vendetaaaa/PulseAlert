package com.pulsealert.core.domain.repository;

import com.pulsealert.core.domain.entity.Ambulance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AmbulanceRepository extends JpaRepository<Ambulance, UUID> {

    List<Ambulance> findByTenantId(String tenantId);

    List<Ambulance> findByTenantIdAndStatus(String tenantId, Ambulance.AmbulanceStatus status);
}
