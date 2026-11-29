package com.fleet.maintenance_service.service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.fleet.maintenance_service.client.TripClient;
import com.fleet.maintenance_service.client.VehicleClient;
import com.fleet.maintenance_service.dto.BreakdownRequest;
import com.fleet.maintenance_service.entity.BreakdownReport;
import com.fleet.maintenance_service.entity.ServicePoint;
import com.fleet.maintenance_service.repository.BreakdownReportRepository;
import com.fleet.maintenance_service.repository.ServicePointRepository;
import feign.FeignException;

@Service
public class BreakdownService {
    private final BreakdownReportRepository reports;
    private final ServicePointRepository points;
    private final VehicleClient vehicles;
    private final TripClient trips;
    private final DistanceCalculator distance;

    public BreakdownService(BreakdownReportRepository reports, ServicePointRepository points,
            VehicleClient vehicles, TripClient trips, DistanceCalculator distance) {
        this.reports = reports; this.points = points; this.vehicles = vehicles; this.trips = trips; this.distance = distance;
    }

    @Transactional
    public BreakdownReport report(BreakdownRequest request, String username) {
        Map<String, Object> trip;
        try { trip = trips.getTrip(request.tripId()); }
        catch (FeignException.NotFound e) { throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip not found"); }
        catch (FeignException e) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Trip service is unavailable"); }
        if (!isActiveTrip(trip.get("status")))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A breakdown can only be reported during an active trip");
        if (!(trip.get("vehicleId") instanceof Number tripVehicle) || tripVehicle.longValue() != request.vehicleId())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vehicle does not match the active trip");

        BreakdownReport report = new BreakdownReport();
        report.setTripId(request.tripId()); report.setVehicleId(request.vehicleId());
        report.setIssueType(request.issueType().name()); report.setDescription(request.description());
        report.setReportedBy(username); report.setRecommendationStatus("GPS_UNAVAILABLE");
        try {
            Map<String, Object> gps = vehicles.latestGps(request.vehicleId());
            double lat = ((Number) gps.get("latitude")).doubleValue();
            double lon = ((Number) gps.get("longitude")).doubleValue();
            if (lat < -90 || lat > 90 || lon < -180 || lon > 180) throw new NumberFormatException("out of range");
            report.setVehicleLatitude(lat); report.setVehicleLongitude(lon);
            report.setGpsSource(String.valueOf(gps.get("source")));
            Object recorded = gps.get("recordedAt");
            if (recorded != null) report.setGpsRecordedAt(Instant.parse(String.valueOf(recorded)));
            List<ServicePoint> candidates = points.findByActiveTrue();
            if (candidates.isEmpty()) report.setRecommendationStatus("NO_SERVICE_POINTS");
            else {
                ServicePoint nearest = candidates.stream().min(Comparator.comparingDouble(p -> distance.haversineKm(lat, lon, p.getLatitude(), p.getLongitude()))).orElseThrow();
                report.setServicePointId(nearest.getId()); report.setServicePointName(nearest.getName());
                report.setServicePointAddress(nearest.getAddress()); report.setServicePointContact(nearest.getContactNumber());
                report.setServicePointLatitude(nearest.getLatitude()); report.setServicePointLongitude(nearest.getLongitude());
                report.setDistanceKm(distance.haversineKm(lat, lon, nearest.getLatitude(), nearest.getLongitude()));
                report.setRecommendationStatus("RECOMMENDED");
            }
        } catch (FeignException.NotFound e) {
            report.setRecommendationStatus("GPS_UNAVAILABLE");
        } catch (FeignException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Vehicle location service is unavailable");
        } catch (NullPointerException | ClassCastException | NumberFormatException e) {
            report.setVehicleLatitude(null); report.setVehicleLongitude(null); report.setRecommendationStatus("GPS_UNAVAILABLE");
        }
        return reports.save(report);
    }

    private boolean isActiveTrip(Object value) {
        if (value == null) return false;
        String status = value.toString().trim().replace('_', ' ').replace('-', ' ').toLowerCase(java.util.Locale.ROOT);
        return status.equals("active") || status.equals("in progress") || status.equals("started");
    }
}
