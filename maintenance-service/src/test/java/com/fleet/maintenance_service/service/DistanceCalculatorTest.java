package com.fleet.maintenance_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class DistanceCalculatorTest {
    private final DistanceCalculator calculator = new DistanceCalculator();
    @Test void calculatesKnownOneDegreeEquatorialDistance() {
        assertEquals(111.195, calculator.haversineKm(0, 0, 0, 1), 0.01);
    }
    @Test void identicalCoordinatesHaveZeroDistance() {
        assertEquals(0, calculator.haversineKm(12.5, 77.5, 12.5, 77.5), 0.000001);
    }
}
