package com.fleet.maintenance_service.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.fleet.maintenance_service.entity.BreakdownReport;

public interface BreakdownReportRepository extends JpaRepository<BreakdownReport, Long> {
    List<BreakdownReport> findAllByOrderByCreatedAtDesc();
}
