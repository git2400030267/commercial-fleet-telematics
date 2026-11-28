package com.fleet.maintenance_service.controller;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.RequestParam;

import jakarta.validation.Valid;
import com.fleet.maintenance_service.client.VehicleClient;
import com.fleet.maintenance_service.entity.Maintenance;
import com.fleet.maintenance_service.repository.MaintenanceRepository;

@RestController
@RequestMapping("/maintenance")
public class MaintenanceController {

    private final MaintenanceRepository repository;
    private final VehicleClient vehicleClient;

    public MaintenanceController(MaintenanceRepository repository, VehicleClient vehicleClient) {
        this.repository = repository;
        this.vehicleClient = vehicleClient;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Maintenance addMaintenance(@Valid @RequestBody Maintenance maintenance) {
        if (maintenance.getStatus() == null || maintenance.getStatus().isBlank()) {
            maintenance.setStatus("Scheduled");
        }
        boolean reserve = isInProgress(maintenance.getStatus());
        if (reserve) reserveVehicle(maintenance.getVehicleId());
        try {
            return repository.saveAndFlush(maintenance);
        } catch (RuntimeException error) {
            if (reserve) releaseVehicle(maintenance.getVehicleId());
            throw error;
        }
    }

    @GetMapping
    public List<Maintenance> getAllMaintenance(@RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "status", required = false) String status) {
        return repository.findAll().stream()
                .filter(m -> status == null || status.equalsIgnoreCase(m.getStatus()))
                .filter(m -> search == null || contains(m.getDescription(), search) || contains(m.getMaintenanceType(), search) || (m.getVehicleId() != null && m.getVehicleId().toString().contains(search)))
                .toList();
    }

    @GetMapping("/{id}")
    public Maintenance getMaintenanceById(@PathVariable("id") Long id) {
        return find(id);
    }
    
    @GetMapping("/vehicles/{vehicleId}/maintenance-history")
    public List<Maintenance> getMaintenanceHistory(@PathVariable("vehicleId") Long vehicleId) {
        return repository.findByVehicleId(vehicleId);
    }
    
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deleteMaintenance(@PathVariable("id") Long id) {
        Maintenance existing = find(id);
        repository.delete(existing);
        repository.flush();
        if (isInProgress(existing.getStatus())) {
            releaseIfNoActiveMaintenance(existing.getVehicleId(), null);
        }
    }
    
    @PutMapping("/{id}")
    @Transactional
    public Maintenance updateMaintenance(@PathVariable("id") Long id, @RequestBody Maintenance maintenance) {
        Maintenance existingMaintenance = find(id);
        Long previousVehicleId = existingMaintenance.getVehicleId();
        boolean previouslyInProgress = isInProgress(existingMaintenance.getStatus());

        if (maintenance.getVehicleId() != null) existingMaintenance.setVehicleId(maintenance.getVehicleId());
        if (maintenance.getMaintenanceType() != null) {
            if (maintenance.getMaintenanceType().isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Maintenance type cannot be blank");
            existingMaintenance.setMaintenanceType(maintenance.getMaintenanceType());
        }
        if (maintenance.getDescription() != null) existingMaintenance.setDescription(maintenance.getDescription());
        if (maintenance.getStatus() != null) {
            if (maintenance.getStatus().isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status cannot be blank");
            existingMaintenance.setStatus(maintenance.getStatus());
        }
        if (maintenance.getMaintenanceDate() != null) existingMaintenance.setMaintenanceDate(maintenance.getMaintenanceDate());
        if (maintenance.getCost() != null) {
            if (maintenance.getCost().signum() < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cost cannot be negative");
            existingMaintenance.setCost(maintenance.getCost());
        }
        if (maintenance.getNextServiceMileage() != null) {
            if (maintenance.getNextServiceMileage() < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Next service mileage cannot be negative");
            existingMaintenance.setNextServiceMileage(maintenance.getNextServiceMileage());
        }
        if (maintenance.getOdometer() != null) {
            if (maintenance.getOdometer() < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Odometer cannot be negative");
            existingMaintenance.setOdometer(maintenance.getOdometer());
        }
        boolean nowInProgress = isInProgress(existingMaintenance.getStatus());
        boolean sameVehicle = java.util.Objects.equals(previousVehicleId, existingMaintenance.getVehicleId());
        boolean reserve = nowInProgress && (!previouslyInProgress || !sameVehicle);
        if (reserve) reserveVehicle(existingMaintenance.getVehicleId());
        Maintenance saved;
        try {
            saved = repository.saveAndFlush(existingMaintenance);
        } catch (RuntimeException error) {
            if (reserve) releaseVehicle(existingMaintenance.getVehicleId());
            throw error;
        }
        if (previouslyInProgress && (!nowInProgress || !sameVehicle)) {
            releaseIfNoActiveMaintenance(previousVehicleId, saved.getId());
        }
        if (previouslyInProgress && nowInProgress && sameVehicle) {
            // Repeated updates are idempotent; vehicle state remains reserved.
        }
        return saved;
    }

    private Maintenance find(Long id) { return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Maintenance record not found")); }
    private boolean contains(String value, String search) { return value != null && value.toLowerCase().contains(search.toLowerCase()); }

    private boolean isInProgress(String status) {
        return status != null && status.equalsIgnoreCase("In Progress");
    }

    private void reserveVehicle(Long vehicleId) {
        if (vehicleId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vehicle ID is required to start maintenance");
        }
        try {
            vehicleClient.transitionAvailability(vehicleId, Map.of("status", "Under Maintenance", "expectedStatuses", List.of("Available")));
        } catch (feign.FeignException.Conflict exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vehicle is not available for maintenance");
        } catch (feign.FeignException.NotFound exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vehicle does not exist");
        } catch (feign.FeignException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Vehicle service is unavailable");
        }
    }

    private void releaseIfNoActiveMaintenance(Long vehicleId, Long currentRecordId) {
        if (vehicleId == null) {
            return;
        }
        if (repository.findByVehicleId(vehicleId).stream()
                .anyMatch(record -> !record.getId().equals(currentRecordId) && isInProgress(record.getStatus()))) {
            return;
        }
        try {
            vehicleClient.transitionAvailability(vehicleId,
                    Map.of("status", "Available", "expectedStatuses", List.of("Under Maintenance")));
        } catch (feign.FeignException.NotFound exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vehicle no longer exists");
        } catch (feign.FeignException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Vehicle availability could not be restored");
        }
    }
    private void releaseVehicle(Long vehicleId) {
        if (vehicleId == null) return;
        try {
            vehicleClient.transitionAvailability(vehicleId,
                    Map.of("status", "Available", "expectedStatuses", List.of("Under Maintenance")));
        } catch (feign.FeignException.NotFound exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vehicle no longer exists");
        } catch (feign.FeignException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Vehicle availability could not be restored");
        }
    }
}
