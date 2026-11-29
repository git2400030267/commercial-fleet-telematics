package com.fleet.maintenance_service.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.fleet.maintenance_service.entity.ServicePoint;

public interface ServicePointRepository extends JpaRepository<ServicePoint, Long> {
    List<ServicePoint> findByActiveTrue();
}
