package com.pulsealert.core.routing;

import org.springframework.stereotype.Component;

import java.time.LocalTime;

@Component
public class TrafficEstimationService {

    private static final double BASE_MINUTES_PER_KILOMETER = 1.2;
    private static final double RUSH_HOUR_MULTIPLIER = 1.6;
    private static final LocalTime MORNING_RUSH_START = LocalTime.of(7, 0);
    private static final LocalTime MORNING_RUSH_END = LocalTime.of(9, 30);
    private static final LocalTime EVENING_RUSH_START = LocalTime.of(16, 0);
    private static final LocalTime EVENING_RUSH_END = LocalTime.of(19, 0);

    public double estimateDelayMinutes(double distanceMeters, LocalTime currentTime) {
        double distanceKilometers = distanceMeters / 1000.0;
        double baseTravelMinutes = distanceKilometers * BASE_MINUTES_PER_KILOMETER;

        if (!isRushHour(currentTime)) {
            return 0.0;
        }

        return baseTravelMinutes * (RUSH_HOUR_MULTIPLIER - 1.0);
    }

    private boolean isRushHour(LocalTime time) {
        boolean morningRush = !time.isBefore(MORNING_RUSH_START) && !time.isAfter(MORNING_RUSH_END);
        boolean eveningRush = !time.isBefore(EVENING_RUSH_START) && !time.isAfter(EVENING_RUSH_END);
        return morningRush || eveningRush;
    }
}
