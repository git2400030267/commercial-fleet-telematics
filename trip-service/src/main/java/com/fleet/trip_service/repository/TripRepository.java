package com.fleet.trip_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import com.fleet.trip_service.entity.Trip;

public interface TripRepository extends JpaRepository<Trip, Long> {
    boolean existsByVehicleIdAndIdNotAndStatusIn(Long vehicleId, Long id, Collection<String> statuses);
}
