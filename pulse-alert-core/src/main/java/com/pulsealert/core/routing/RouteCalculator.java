package com.pulsealert.core.routing;

import com.pulsealert.common.exception.ERCapacityExceededException;
import com.pulsealert.common.model.EmergencySeverity;
import com.pulsealert.core.domain.entity.Hospital;
import org.locationtech.jts.geom.Point;
import org.springframework.stereotype.Component;

@Component
public class RouteCalculator {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;
    private static final double DISTANCE_WEIGHT = 1.0;
    private static final double ER_WAIT_WEIGHT_PER_MINUTE = 45.0;
    private static final double TRAFFIC_DELAY_WEIGHT_PER_MINUTE = 60.0;

    public double distanceMeters(Point origin, Point destination) {
        double lat1 = Math.toRadians(origin.getY());
        double lat2 = Math.toRadians(destination.getY());
        double deltaLat = Math.toRadians(destination.getY() - origin.getY());
        double deltaLon = Math.toRadians(destination.getX() - origin.getX());

        double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(deltaLon / 2) * Math.sin(deltaLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_METERS * c;
    }

    public double severityUrgencyMultiplier(EmergencySeverity severity) {
        return switch (severity) {
            case CRITICAL -> 2.5;
            case HIGH -> 1.8;
            case MODERATE -> 1.3;
            case LOW -> 1.1;
            case ROUTINE -> 1.0;
        };
    }

    public double computeEdgeCost(Point origin, Hospital destination, double trafficDelayMinutes, EmergencySeverity severity) {
        if (!destination.hasCapacity()) {
            throw new ERCapacityExceededException("Hospital " + destination.getId() + " has no available ER capacity");
        }

        double distance = distanceMeters(origin, destination.getLocation());
        double erWaitPenalty = destination.getErWaitMinutes() * ER_WAIT_WEIGHT_PER_MINUTE;
        double trafficPenalty = trafficDelayMinutes * TRAFFIC_DELAY_WEIGHT_PER_MINUTE;
        double baseCost = (distance * DISTANCE_WEIGHT) + erWaitPenalty + trafficPenalty;
        double urgencyMultiplier = severityUrgencyMultiplier(severity);

        return baseCost * urgencyMultiplier;
    }

    public static String toWkt(Point point) {
        return "POINT(%s %s)".formatted(point.getX(), point.getY());
    }
}
