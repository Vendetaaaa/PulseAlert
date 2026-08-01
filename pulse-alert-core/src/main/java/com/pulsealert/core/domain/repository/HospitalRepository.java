package com.pulsealert.core.domain.repository;

import com.pulsealert.core.domain.entity.Hospital;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface HospitalRepository extends JpaRepository<Hospital, UUID> {

    List<Hospital> findByTenantId(String tenantId);

    @Query(value = """
            SELECT h.* FROM hospitals h
            WHERE h.tenant_id = :tenantId
            AND h.available_beds > 0
            AND ST_DWithin(h.location::geography, ST_GeomFromText(:originWkt, 4326)::geography, :radiusMeters)
            ORDER BY ST_Distance(h.location::geography, ST_GeomFromText(:originWkt, 4326)::geography) ASC
            """, nativeQuery = true)
    List<Hospital> findAvailableHospitalsNear(@Param("tenantId") String tenantId,
                                               @Param("originWkt") String originWkt,
                                               @Param("radiusMeters") double radiusMeters);
}
