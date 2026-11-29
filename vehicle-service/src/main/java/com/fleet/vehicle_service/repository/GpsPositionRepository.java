package com.fleet.vehicle_service.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.fleet.vehicle_service.entity.GpsPosition;

public interface GpsPositionRepository extends JpaRepository<GpsPosition, Long> {
    Optional<GpsPosition> findTopByVehicleIdOrderByRecordedAtDescIdDesc(Long vehicleId);
}
