package com.fleet.maintenance_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.fleet.maintenance_service.client.TripClient;
import com.fleet.maintenance_service.client.VehicleClient;
import com.fleet.maintenance_service.dto.BreakdownRequest;
import com.fleet.maintenance_service.entity.BreakdownReport;
import com.fleet.maintenance_service.entity.ServicePoint;
import com.fleet.maintenance_service.repository.BreakdownReportRepository;
import com.fleet.maintenance_service.repository.ServicePointRepository;

@ExtendWith(MockitoExtension.class)
class BreakdownServiceTest {
    @Mock BreakdownReportRepository reports;
    @Mock ServicePointRepository points;
    @Mock VehicleClient vehicles;
    @Mock TripClient trips;
    @Mock DistanceCalculator distance;
    @InjectMocks BreakdownService service;

    @Test void reportsAndRecommendsNearestPointUsingGps() {
        when(trips.getTrip(7L)).thenReturn(Map.of("status", "Active", "vehicleId", 3));
        when(vehicles.latestGps(3L)).thenReturn(Map.of("latitude", 12.0, "longitude", 77.0, "source", "tracker", "recordedAt", "2026-01-01T00:00:00Z"));
        ServicePoint far = point("Far", 13.0, 78.0);
        ServicePoint near = point("Near", 12.01, 77.01);
        when(points.findByActiveTrue()).thenReturn(List.of(far, near));
        when(distance.haversineKm(12.0, 77.0, 13.0, 78.0)).thenReturn(150.0);
        when(distance.haversineKm(12.0, 77.0, 12.01, 77.01)).thenReturn(1.5);
        when(reports.save(any())).thenAnswer(call -> call.getArgument(0));

        BreakdownReport result = service.report(new BreakdownRequest(7L, 3L, BreakdownRequest.IssueType.ENGINE_FAILURE, "Stalled"), "driver");

        assertEquals("RECOMMENDED", result.getRecommendationStatus());
        assertEquals("Near", result.getServicePointName());
        assertEquals("tracker", result.getGpsSource());
        verify(reports).save(result);
    }

    @Test void savesBreakdownWithoutRecommendationWhenGpsIsMissing() {
        when(trips.getTrip(7L)).thenReturn(Map.of("status", "Active", "vehicleId", 3));
        when(vehicles.latestGps(3L)).thenReturn(Map.of());
        when(reports.save(any())).thenAnswer(call -> call.getArgument(0));

        BreakdownReport result = service.report(new BreakdownRequest(7L, 3L, BreakdownRequest.IssueType.ACCIDENT, null), "driver");

        assertEquals("GPS_UNAVAILABLE", result.getRecommendationStatus());
        assertEquals(null, result.getServicePointId());
        verify(points, never()).findByActiveTrue();
        ArgumentCaptor<BreakdownReport> saved = ArgumentCaptor.forClass(BreakdownReport.class);
        verify(reports).save(saved.capture());
        assertEquals("ACCIDENT", saved.getValue().getIssueType());
    }

    @Test void savesBreakdownWhenThereAreNoServicePoints() {
        when(trips.getTrip(7L)).thenReturn(Map.of("status", "Active", "vehicleId", 3));
        when(vehicles.latestGps(3L)).thenReturn(Map.of("latitude", 12.0, "longitude", 77.0, "source", "tracker"));
        when(points.findByActiveTrue()).thenReturn(List.of());
        when(reports.save(any())).thenAnswer(call -> call.getArgument(0));

        BreakdownReport result = service.report(new BreakdownRequest(7L, 3L, BreakdownRequest.IssueType.OTHER, null), "driver");

        assertEquals("NO_SERVICE_POINTS", result.getRecommendationStatus());
        assertEquals(null, result.getServicePointId());
    }

    @Test void acceptsPersistedInProgressTripStatus() {
        when(trips.getTrip(7L)).thenReturn(Map.of("status", "IN_PROGRESS", "vehicleId", 3));
        when(vehicles.latestGps(3L)).thenReturn(Map.of());
        when(reports.save(any())).thenAnswer(call -> call.getArgument(0));

        BreakdownReport result = service.report(new BreakdownRequest(7L, 3L, BreakdownRequest.IssueType.TYRE_PUNCTURE, null), "driver");

        assertEquals("GPS_UNAVAILABLE", result.getRecommendationStatus());
        verify(reports).save(result);
    }

    private ServicePoint point(String name, double latitude, double longitude) {
        ServicePoint point = new ServicePoint(); point.setName(name); point.setAddress("Road");
        point.setLatitude(latitude); point.setLongitude(longitude); point.setContactNumber("123");
        return point;
    }
}
