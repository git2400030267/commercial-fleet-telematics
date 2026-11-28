
package com.fleet.trip_service.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestParam;

import com.fleet.trip_service.client.VehicleClient;
import com.fleet.trip_service.entity.Trip;
import com.fleet.trip_service.repository.TripRepository;

@RestController
@RequestMapping("/trips")
public class TripController {

    private final TripRepository repository;
    private final VehicleClient vehicleClient;

    public TripController(TripRepository repository,
                          VehicleClient vehicleClient) {
        this.repository = repository;
        this.vehicleClient = vehicleClient;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Trip addTrip(@Valid @RequestBody Trip trip) {
        if (trip.getStatus() == null || trip.getStatus().isBlank()) trip.setStatus("Planned");
        if (trip.getProgress() == null) trip.setProgress(0);
        validateDateRange(trip.getStartDate(), trip.getEndDate());
        validateStatus(trip.getStatus());
        if (isTerminal(trip.getStatus())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A new trip must be Planned or Active");
        if (isActive(trip.getStatus()) && trip.getVehicleId() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An active trip requires an assigned vehicle");
        Trip saved = repository.save(trip);
        boolean reserved = false;
        try {
            if (saved.getVehicleId() != null) {
                reserveVehicle(saved.getVehicleId(), saved.getId());
                reserved = true;
                if (isActive(saved.getStatus())) transitionVehicle(saved.getVehicleId(), "On Trip:" + saved.getId(), List.of("Reserved:" + saved.getId()));
            }
            return saved;
        } catch (RuntimeException error) {
            if (reserved) releaseVehicle(saved.getVehicleId(), saved.getId());
            repository.delete(saved);
            throw error;
        }
    }

    @GetMapping
    public List<Trip> getAllTrips(@RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "status", required = false) String status) {
        return repository.findAll().stream()
            .filter(t -> status == null || status.equalsIgnoreCase(t.getStatus()))
            .filter(t -> search == null || (t.getSource() != null && t.getSource().toLowerCase().contains(search.toLowerCase())) || (t.getDestination() != null && t.getDestination().toLowerCase().contains(search.toLowerCase())) || (t.getDriverName() != null && t.getDriverName().toLowerCase().contains(search.toLowerCase())))
            .toList();
    }

    @GetMapping("/{id}")
    public Trip getTripById(@PathVariable("id") Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Trip not found"));
    }

    @PutMapping("/{id}/assign")
    @Transactional
    public Trip assignTrip(@PathVariable("id") Long id,
                           @RequestBody Trip trip) {
        Trip existingTrip = findTrip(id);
        if (trip.getVehicleId() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vehicle ID is required");
        if (!"Planned".equals(normalizeStatus(existingTrip.getStatus()))) throw new ResponseStatusException(HttpStatus.CONFLICT, "Only planned trips can be assigned or reassigned");
        Long oldVehicleId = existingTrip.getVehicleId();
        boolean reservedNew = !trip.getVehicleId().equals(oldVehicleId);
        if (reservedNew) reserveVehicle(trip.getVehicleId(), id);
        if (trip.getDriverName() != null) existingTrip.setDriverName(trip.getDriverName());
        existingTrip.setVehicleId(trip.getVehicleId());
        try {
            Trip saved = repository.save(existingTrip);
            if (reservedNew && oldVehicleId != null) releaseVehicle(oldVehicleId, id);
            return saved;
        } catch (RuntimeException error) {
            if (reservedNew) releaseVehicle(trip.getVehicleId(), id);
            throw error;
        }
    }

    @PutMapping("/{id}/status")
    @Transactional
    public Trip updateStatus(@PathVariable("id") Long id,
                             @Valid @RequestBody TripStatusRequest request) {
        Trip existingTrip = findTrip(id);
        String target = normalizeStatus(request.status());
        validateStatus(target);
        String current = normalizeStatus(existingTrip.getStatus());
        if (target.equals(current)) {
            if (isTerminal(target) && existingTrip.getVehicleId() != null) releaseVehicle(existingTrip.getVehicleId(), id);
            return existingTrip;
        }
        if ("Active".equals(target)) {
            if (!"Planned".equals(current)) throw new ResponseStatusException(HttpStatus.CONFLICT, "Only planned trips can be started");
            if (existingTrip.getVehicleId() != null) {
                ensureExclusiveAssignment(existingTrip.getVehicleId(), existingTrip);
                Map<String, Object> vehicle = lookupVehicle(existingTrip.getVehicleId());
                String vehicleStatus = String.valueOf(vehicle.get("status"));
                if ("Available".equalsIgnoreCase(vehicleStatus)) reserveVehicle(existingTrip.getVehicleId(), id);
                transitionVehicle(existingTrip.getVehicleId(), "On Trip:" + id, List.of("Reserved:" + id));
            }
        } else if (isTerminal(target)) {
            if (!List.of("Planned", "Active").contains(current)) throw new ResponseStatusException(HttpStatus.CONFLICT, "Trip is already finished");
        } else if (!"Planned".equals(current)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Trip status cannot be changed from " + current);
        }
        existingTrip.setStatus(target);
        Trip saved = repository.save(existingTrip);
        if (isTerminal(target) && saved.getVehicleId() != null) releaseVehicle(saved.getVehicleId(), id);
        return saved;
    }

    @PutMapping("/{id}")
    @Transactional
    public Trip updateTrip(@PathVariable("id") Long id,
                           @RequestBody Trip trip) {
        Trip existingTrip = findTrip(id);

        if (isTerminal(existingTrip.getStatus())) throw new ResponseStatusException(HttpStatus.CONFLICT, "A finished trip cannot be edited");
        if ("Active".equals(normalizeStatus(existingTrip.getStatus())) && trip.getVehicleId() != null
                && !trip.getVehicleId().equals(existingTrip.getVehicleId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An active trip cannot be reassigned");
        }
        if (trip.getSource() != null && trip.getSource().isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Source cannot be blank");
        if (trip.getDestination() != null && trip.getDestination().isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Destination cannot be blank");
        if (trip.getProgress() != null && (trip.getProgress() < 0 || trip.getProgress() > 100)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Progress must be between 0 and 100");
        validateDateRange(trip.getStartDate() != null ? trip.getStartDate() : existingTrip.getStartDate(),
                trip.getEndDate() != null ? trip.getEndDate() : existingTrip.getEndDate());
        if (trip.getStatus() != null) {
            String status = normalizeStatus(trip.getStatus()); validateStatus(status);
            if (!status.equals(normalizeStatus(existingTrip.getStatus()))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use the trip status endpoint to start, complete, or cancel a trip");
            }
        }
        Long oldVehicleId = existingTrip.getVehicleId();
        Long requestedVehicleId = trip.getVehicleId();
        boolean reserveNew = requestedVehicleId != null && !requestedVehicleId.equals(oldVehicleId);
        if (reserveNew) reserveVehicle(requestedVehicleId, id);
        if (trip.getSource() != null) existingTrip.setSource(trip.getSource());
        if (trip.getDestination() != null) existingTrip.setDestination(trip.getDestination());
        if (trip.getDriverName() != null) existingTrip.setDriverName(trip.getDriverName());
        if (requestedVehicleId != null) existingTrip.setVehicleId(requestedVehicleId);
        if (trip.getStartDate() != null) existingTrip.setStartDate(trip.getStartDate());
        if (trip.getEndDate() != null) existingTrip.setEndDate(trip.getEndDate());
        if (trip.getProgress() != null) existingTrip.setProgress(trip.getProgress());
        try {
            Trip saved = repository.save(existingTrip);
            if (reserveNew && oldVehicleId != null) releaseVehicle(oldVehicleId, id);
            return saved;
        } catch (RuntimeException error) {
            if (reserveNew) releaseVehicle(requestedVehicleId, id);
            throw error;
        }
    }

    @PutMapping("/{id}/progress")
    @Transactional
    public Trip updateProgress(@PathVariable("id") Long id, @Valid @RequestBody ProgressRequest request) {
        Trip trip = findTrip(id);
        trip.setProgress(request.progress());
        if (request.progress() == 100) return updateStatus(id, new TripStatusRequest("Completed"));
        if (isTerminal(trip.getStatus())) throw new ResponseStatusException(HttpStatus.CONFLICT, "A finished trip cannot be updated");
        return repository.save(trip);
    }

    public record ProgressRequest(@NotNull @Min(0) @Max(100) Integer progress) {}
    public record TripStatusRequest(@jakarta.validation.constraints.NotBlank String status) {}

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deleteTrip(@PathVariable("id") Long id) {
        Trip existingTrip = findTrip(id);
        if (isActive(existingTrip.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An active trip cannot be deleted; complete or cancel it first");
        }
        if (existingTrip.getVehicleId() != null) {
            releaseVehicle(existingTrip.getVehicleId(), id);
        }
        repository.delete(existingTrip);
    }

    @GetMapping("/vehicle/{id}")
    public Object getVehicle(@PathVariable("id") Long id) {
        return vehicleClient.getVehicle(id);
    }

    private Trip findTrip(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Trip not found"));
    }

    private void reserveVehicle(Long vehicleId, Long tripId) {
        ensureExclusiveAssignment(vehicleId, repository.findById(tripId).orElseThrow());
        try {
            java.util.Map<String, Object> vehicle = vehicleClient.getVehicle(vehicleId);
            if (vehicle.get("status") != null && !"Available".equalsIgnoreCase(String.valueOf(vehicle.get("status")))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Vehicle is not available for assignment");
            }
            transitionVehicle(vehicleId, "Reserved:" + tripId, List.of("Available"));
        }
        catch (ResponseStatusException ex) { throw ex; }
        catch (feign.FeignException.NotFound ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vehicle does not exist"); }
        catch (feign.FeignException ex) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Vehicle service is unavailable"); }
    }

    private void ensureExclusiveAssignment(Long vehicleId, Trip trip) {
        if (repository.existsByVehicleIdAndIdNotAndStatusIn(vehicleId, trip.getId(), List.of("Planned", "Active"))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vehicle is already assigned to another open trip");
        }
    }

    private Map<String, Object> lookupVehicle(Long id) {
        try { return vehicleClient.getVehicle(id); }
        catch (feign.FeignException.NotFound ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vehicle does not exist"); }
        catch (feign.FeignException ex) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Vehicle service is unavailable"); }
    }

    private void transitionVehicle(Long id, String target, List<String> expected) {
        try {
            vehicleClient.transitionAvailability(id, Map.of("status", target, "expectedStatuses", expected));
        } catch (feign.FeignException.Conflict ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vehicle is no longer available");
        } catch (feign.FeignException.NotFound ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vehicle does not exist");
        } catch (feign.FeignException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Vehicle service is unavailable");
        }
    }

    private void releaseVehicle(Long id, Long tripId) {
        if (id == null) return;
        try {
            vehicleClient.transitionAvailability(id, Map.of("status", "Available", "expectedStatuses", List.of("Reserved:" + tripId, "On Trip:" + tripId)));
        } catch (feign.FeignException.Conflict ex) {
            // A later workflow may already own the vehicle; never release another trip's reservation.
        } catch (feign.FeignException.NotFound ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Assigned vehicle no longer exists");
        } catch (feign.FeignException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Vehicle availability could not be restored");
        }
    }

    private String normalizeStatus(String status) {
        if (status == null) return "Planned";
        return switch (status.trim().toLowerCase()) {
            case "planned" -> "Planned"; case "active", "in progress", "started" -> "Active";
            case "completed", "complete", "done" -> "Completed"; case "cancelled", "canceled" -> "Cancelled";
            default -> status.trim();
        };
    }
    private void validateStatus(String status) {
        if (!List.of("Planned", "Active", "Completed", "Cancelled").contains(status))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported trip status");
    }
    private void validateDateRange(java.time.LocalDateTime start, java.time.LocalDateTime end) {
        if (start != null && end != null && end.isBefore(start)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Trip end date must not be before its start date");
        }
    }
    private boolean isActive(String status) { return "Active".equalsIgnoreCase(status); }
    private boolean isTerminal(String status) { return List.of("Completed", "Cancelled").contains(normalizeStatus(status)); }
}
