package com.pulsealert.core.routing;

import com.pulsealert.common.exception.ERCapacityExceededException;
import com.pulsealert.common.model.EmergencySeverity;
import com.pulsealert.core.domain.entity.Hospital;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DijkstraRoutingEngineTest {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    private final RouteCalculator routeCalculator = new RouteCalculator();
    private final DijkstraRoutingEngine routingEngine = new DijkstraRoutingEngine(routeCalculator);

    private Point point(double longitude, double latitude) {
        return GEOMETRY_FACTORY.createPoint(new Coordinate(longitude, latitude));
    }

    private Hospital hospital(String name, Point location, int availableBeds, int erWaitMinutes) {
        Hospital hospital = new Hospital("tenant-a", name, "test address", 100, availableBeds, erWaitMinutes, List.of(), location);
        hospital.setId(UUID.randomUUID());
        return hospital;
    }

    @Test
    void selectsClosestHospitalWithCapacityWhenAllElseIsEqual() {
        Point origin = point(-73.9857, 40.7484);
        Hospital closeHospital = hospital("Close General", point(-73.9857, 40.7584), 10, 5);
        Hospital farHospital = hospital("Far Medical", point(-73.5000, 40.9000), 10, 5);

        DijkstraRoutingEngine.RouteResult result = routingEngine.findOptimalHospital(
                origin, List.of(closeHospital, farHospital), EmergencySeverity.MODERATE, Map.of());

        assertThat(result.selectedHospital().getName()).isEqualTo("Close General");
        assertThat(result.totalCost()).isGreaterThan(0.0);
    }

    @Test
    void skipsHospitalsWithoutCapacityAndSelectsNextBest() {
        Point origin = point(-73.9857, 40.7484);
        Hospital fullHospital = hospital("Full ER", point(-73.9857, 40.7500), 0, 2);
        Hospital availableHospital = hospital("Available ER", point(-73.9800, 40.7600), 5, 2);

        DijkstraRoutingEngine.RouteResult result = routingEngine.findOptimalHospital(
                origin, List.of(fullHospital, availableHospital), EmergencySeverity.HIGH, Map.of());

        assertThat(result.selectedHospital().getName()).isEqualTo("Available ER");
    }

    @Test
    void throwsWhenNoCandidateHospitalsProvided() {
        Point origin = point(-73.9857, 40.7484);

        assertThatThrownBy(() -> routingEngine.findOptimalHospital(origin, List.of(), EmergencySeverity.CRITICAL, Map.of()))
                .isInstanceOf(ERCapacityExceededException.class);
    }

    @Test
    void throwsWhenAllCandidatesLackCapacity() {
        Point origin = point(-73.9857, 40.7484);
        Hospital fullHospitalOne = hospital("Full One", point(-73.9857, 40.7500), 0, 2);
        Hospital fullHospitalTwo = hospital("Full Two", point(-73.9800, 40.7600), 0, 2);

        assertThatThrownBy(() -> routingEngine.findOptimalHospital(
                origin, List.of(fullHospitalOne, fullHospitalTwo), EmergencySeverity.CRITICAL, Map.of()))
                .isInstanceOf(ERCapacityExceededException.class);
    }

    @Test
    void higherSeverityProducesHigherEdgeCostForSameHospital() {
        Point origin = point(-73.9857, 40.7484);
        Hospital destination = hospital("Cost Test Hospital", point(-73.9857, 40.7584), 10, 10);

        double routineCost = routeCalculator.computeEdgeCost(origin, destination, 0.0, EmergencySeverity.ROUTINE);
        double criticalCost = routeCalculator.computeEdgeCost(origin, destination, 0.0, EmergencySeverity.CRITICAL);

        assertThat(criticalCost).isGreaterThan(routineCost);
    }

    @Test
    void longerErWaitProducesHigherEdgeCostForSameDistance() {
        Point origin = point(-73.9857, 40.7484);
        Point destinationPoint = point(-73.9857, 40.7584);
        Hospital shortWaitHospital = hospital("Short Wait", destinationPoint, 10, 5);
        Hospital longWaitHospital = hospital("Long Wait", destinationPoint, 10, 45);

        double shortWaitCost = routeCalculator.computeEdgeCost(origin, shortWaitHospital, 0.0, EmergencySeverity.MODERATE);
        double longWaitCost = routeCalculator.computeEdgeCost(origin, longWaitHospital, 0.0, EmergencySeverity.MODERATE);

        assertThat(longWaitCost).isGreaterThan(shortWaitCost);
    }

    @Test
    void trafficDelayIncreasesEdgeCost() {
        Point origin = point(-73.9857, 40.7484);
        Hospital destination = hospital("Traffic Test Hospital", point(-73.9857, 40.7584), 10, 5);

        double noDelayCost = routeCalculator.computeEdgeCost(origin, destination, 0.0, EmergencySeverity.MODERATE);
        double withDelayCost = routeCalculator.computeEdgeCost(origin, destination, 20.0, EmergencySeverity.MODERATE);

        assertThat(withDelayCost).isGreaterThan(noDelayCost);
    }

    @Test
    void computeEdgeCostThrowsWhenDestinationHasNoCapacity() {
        Point origin = point(-73.9857, 40.7484);
        Hospital fullHospital = hospital("No Capacity", point(-73.9857, 40.7584), 0, 5);

        assertThatThrownBy(() -> routeCalculator.computeEdgeCost(origin, fullHospital, 0.0, EmergencySeverity.MODERATE))
                .isInstanceOf(ERCapacityExceededException.class);
    }
}
