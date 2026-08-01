package com.pulsealert.core;

import com.pulsealert.core.domain.entity.Hospital;
import com.pulsealert.core.domain.repository.HospitalRepository;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class TenantIsolationTest {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
            DockerImageName.parse("postgis/postgis:16-3.4").asCompatibleSubstituteFor("postgres"));

    @Autowired
    private HospitalRepository hospitalRepository;

    private Point point(double longitude, double latitude) {
        return GEOMETRY_FACTORY.createPoint(new Coordinate(longitude, latitude));
    }

    @Test
    void tenantAHospitalsAreNotVisibleToTenantB() {
        Hospital hospitalForTenantA = new Hospital("tenant-a", "Tenant A General", "1 Test Ave",
                50, 10, 5, List.of("Cardiology"), point(-73.9857, 40.7484));
        Hospital hospitalForTenantB = new Hospital("tenant-b", "Tenant B Medical", "2 Test Ave",
                80, 20, 8, List.of("Trauma"), point(-118.2437, 34.0522));

        hospitalRepository.save(hospitalForTenantA);
        hospitalRepository.save(hospitalForTenantB);

        List<Hospital> tenantAHospitals = hospitalRepository.findByTenantId("tenant-a");
        List<Hospital> tenantBHospitals = hospitalRepository.findByTenantId("tenant-b");

        assertThat(tenantAHospitals).hasSize(1);
        assertThat(tenantAHospitals.get(0).getName()).isEqualTo("Tenant A General");
        assertThat(tenantBHospitals).hasSize(1);
        assertThat(tenantBHospitals.get(0).getName()).isEqualTo("Tenant B Medical");

        assertThat(tenantAHospitals).noneMatch(h -> h.getTenantId().equals("tenant-b"));
        assertThat(tenantBHospitals).noneMatch(h -> h.getTenantId().equals("tenant-a"));
    }

    @Test
    void spatialQueryOnlyReturnsHospitalsWithinTenantAndRadius() {
        Point nearOrigin = point(-73.9857, 40.7484);
        Point farAway = point(-118.2437, 34.0522);

        Hospital nearbyTenantAHospital = new Hospital("tenant-a", "Nearby Tenant A", "3 Test Ave",
                40, 15, 4, List.of("ER"), nearOrigin);
        Hospital farTenantAHospital = new Hospital("tenant-a", "Far Tenant A", "4 Test Ave",
                40, 15, 4, List.of("ER"), farAway);
        Hospital nearbyTenantBHospital = new Hospital("tenant-b", "Nearby Tenant B", "5 Test Ave",
                40, 15, 4, List.of("ER"), nearOrigin);

        hospitalRepository.save(nearbyTenantAHospital);
        hospitalRepository.save(farTenantAHospital);
        hospitalRepository.save(nearbyTenantBHospital);

        String originWkt = "POINT(-73.9857 40.7484)";
        List<Hospital> results = hospitalRepository.findAvailableHospitalsNear("tenant-a", originWkt, 5000.0);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getName()).isEqualTo("Nearby Tenant A");
    }

    @Test
    void spatialQueryExcludesHospitalsWithNoAvailableCapacity() {
        Point origin = point(-73.9857, 40.7484);

        Hospital fullHospital = new Hospital("tenant-a", "Full Tenant A ER", "6 Test Ave",
                20, 0, 3, List.of("ER"), origin);
        Hospital availableHospital = new Hospital("tenant-a", "Open Tenant A ER", "7 Test Ave",
                20, 4, 3, List.of("ER"), origin);

        hospitalRepository.save(fullHospital);
        hospitalRepository.save(availableHospital);

        List<Hospital> results = hospitalRepository.findAvailableHospitalsNear("tenant-a", "POINT(-73.9857 40.7484)", 5000.0);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getName()).isEqualTo("Open Tenant A ER");
    }
}
