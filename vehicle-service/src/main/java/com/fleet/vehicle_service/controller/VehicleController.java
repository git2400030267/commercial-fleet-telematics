package com.fleet.vehicle_service.controller;

import com.fleet.vehicle_service.entity.Vehicle;
import com.fleet.vehicle_service.repository.VehicleRepository;
import com.fleet.vehicle_service.entity.GpsPosition;
import com.fleet.vehicle_service.repository.GpsPositionRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/vehicles")
public class VehicleController {
    private final VehicleRepository repository;
    private final GpsPositionRepository gpsRepository;
    public VehicleController(VehicleRepository repository, GpsPositionRepository gpsRepository) { this.repository = repository; this.gpsRepository = gpsRepository; }

    @PostMapping("/{id}/gps") @ResponseStatus(HttpStatus.CREATED)
    public GpsPosition recordGpsPosition(@PathVariable Long id, @Valid @RequestBody GpsRequest request) {
        find(id);
        GpsPosition position = new GpsPosition();
        position.setVehicleId(id); position.setLatitude(request.latitude());
        position.setLongitude(request.longitude()); position.setSource(request.source().trim());
        return gpsRepository.save(position);
    }

    @GetMapping("/{id}/gps/latest")
    public GpsPosition latestGpsPosition(@PathVariable Long id) {
        find(id);
        return gpsRepository.findTopByVehicleIdOrderByRecordedAtDescIdDesc(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No GPS position is available for this vehicle"));
    }

    public record GpsRequest(@jakarta.validation.constraints.NotNull @jakarta.validation.constraints.DecimalMin("-90.0") @jakarta.validation.constraints.DecimalMax("90.0") Double latitude,
            @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.DecimalMin("-180.0") @jakarta.validation.constraints.DecimalMax("180.0") Double longitude,
            @NotBlank @jakarta.validation.constraints.Size(max = 32) String source) {}

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public Vehicle addVehicle(@Valid @RequestBody Vehicle vehicle) {
        if (repository.existsByVehicleNumberIgnoreCase(vehicle.getVehicleNumber().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration number is already in use");
        }
        vehicle.setVehicleNumber(vehicle.getVehicleNumber().trim());
        if (vehicle.getStatus() == null || vehicle.getStatus().isBlank()) {
            vehicle.setStatus("Available");
        }
        return repository.save(vehicle);
    }
    @GetMapping
    public List<Vehicle> getAllVehicles(@RequestParam(name = "search", required = false) String search,
            @RequestParam(required = false, name = "type") String type, @RequestParam(required = false, name = "status") String status) {
        return repository.findAll().stream()
                .filter(v -> search == null || contains(v.getVehicleNumber(), search) || contains(v.getModel(), search) || contains(v.getDriverName(), search))
                .filter(v -> type == null || type.equalsIgnoreCase(v.getVehicleType()))
                .filter(v -> status == null || status.equalsIgnoreCase(v.getStatus())).toList();
    }
    @GetMapping("/{id}")
    public Vehicle getVehicleById(@PathVariable("id") Long id) { return find(id); }
    @PutMapping("/{id}")
    public Vehicle updateVehicle(@PathVariable("id") Long id, @RequestBody Vehicle vehicle) {
        Vehicle current = find(id);
        if (vehicle.getVehicleNumber() != null && !vehicle.getVehicleNumber().isBlank()) {
            String number = vehicle.getVehicleNumber().trim();
            if (repository.existsByVehicleNumberIgnoreCaseAndIdNot(number, id)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration number is already in use");
            }
            current.setVehicleNumber(number);
        }
        if (vehicle.getStatus() != null && !vehicle.getStatus().equalsIgnoreCase(current.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Availability changes must use a trip or maintenance workflow");
        }
        if (vehicle.getVehicleType() != null) current.setVehicleType(vehicle.getVehicleType());
        if (vehicle.getModel() != null) current.setModel(vehicle.getModel());
        if (vehicle.getDriverName() != null) current.setDriverName(vehicle.getDriverName());
        if (vehicle.getCurrentMileage() != null && vehicle.getCurrentMileage() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current mileage cannot be negative");
        }
        if (vehicle.getCurrentMileage() != null) current.setCurrentMileage(vehicle.getCurrentMileage());
        if (vehicle.getLocation() != null) current.setLocation(vehicle.getLocation());
        return repository.save(current);
    }
    @PutMapping("/{id}/availability")
    public Vehicle transitionAvailability(@PathVariable("id") Long id, @Valid @RequestBody AvailabilityRequest request) {
        Vehicle current = find(id);
        String target = request.status().trim();
        if (target.equalsIgnoreCase(current.getStatus())) return current;
        List<String> expected = request.expectedStatuses().stream().map(s -> s.toLowerCase(Locale.ROOT)).toList();
        if (expected.isEmpty() || repository.transitionStatus(id, target, expected) != 1) {
            current = find(id);
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Vehicle availability changed; current status is " + current.getStatus());
        }
        return find(id);
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteVehicle(@PathVariable("id") Long id) {
        Vehicle vehicle = find(id);
        if (vehicle.getStatus() != null && !vehicle.getStatus().equalsIgnoreCase("Available")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only available vehicles can be deleted");
        }
        repository.delete(vehicle);
    }
    public record AvailabilityRequest(@jakarta.validation.constraints.NotBlank String status,
            @jakarta.validation.constraints.NotEmpty List<@jakarta.validation.constraints.NotBlank String> expectedStatuses) {}
    private Vehicle find(Long id) { return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vehicle not found")); }
    private boolean contains(String value, String term) { return value != null && value.toLowerCase().contains(term.toLowerCase()); }
}
