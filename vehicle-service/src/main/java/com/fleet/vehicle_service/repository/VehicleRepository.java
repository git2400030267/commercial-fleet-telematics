package com.fleet.vehicle_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import com.fleet.vehicle_service.entity.Vehicle;
import java.util.Collection;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    boolean existsByVehicleNumberIgnoreCase(String vehicleNumber);
    boolean existsByVehicleNumberIgnoreCaseAndIdNot(String vehicleNumber, Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("update Vehicle v set v.status = :status where v.id = :id and lower(v.status) in :expectedStatuses")
    int transitionStatus(@Param("id") Long id, @Param("status") String status,
                         @Param("expectedStatuses") Collection<String> expectedStatuses);
}
