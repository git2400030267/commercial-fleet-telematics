package com.fleet.maintenance_service.controller;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.Valid;
import com.fleet.maintenance_service.dto.BreakdownRequest;
import com.fleet.maintenance_service.dto.ServicePointRequest;
import com.fleet.maintenance_service.entity.BreakdownReport;
import com.fleet.maintenance_service.entity.ServicePoint;
import com.fleet.maintenance_service.repository.BreakdownReportRepository;
import com.fleet.maintenance_service.repository.ServicePointRepository;
import com.fleet.maintenance_service.service.BreakdownService;

@RestController
@RequestMapping("/maintenance")
public class BreakdownController {
    private final BreakdownService breakdowns;
    private final BreakdownReportRepository reports;
    private final ServicePointRepository points;
    public BreakdownController(BreakdownService breakdowns, BreakdownReportRepository reports, ServicePointRepository points) {
        this.breakdowns = breakdowns; this.reports = reports; this.points = points;
    }
    @PostMapping("/breakdowns") @ResponseStatus(HttpStatus.CREATED)
    public BreakdownReport report(@Valid @RequestBody BreakdownRequest request, Authentication authentication) {
        return breakdowns.report(request, authentication.getName());
    }
    @GetMapping("/breakdowns") public List<BreakdownReport> reports() { return reports.findAllByOrderByCreatedAtDesc(); }
    @GetMapping("/service-points") public List<ServicePoint> servicePoints() { return points.findByActiveTrue(); }
    @PostMapping("/service-points") @ResponseStatus(HttpStatus.CREATED)
    public ServicePoint createServicePoint(@Valid @RequestBody ServicePointRequest request) {
        ServicePoint point = new ServicePoint(); apply(point, request); return points.save(point);
    }
    @PutMapping("/service-points/{id}")
    public ServicePoint updateServicePoint(@PathVariable Long id, @Valid @RequestBody ServicePointRequest request) {
        ServicePoint point = points.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service point not found"));
        apply(point, request); return points.save(point);
    }
    @DeleteMapping("/service-points/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateServicePoint(@PathVariable Long id) {
        ServicePoint point = points.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service point not found"));
        point.setActive(false); points.save(point);
    }
    private void apply(ServicePoint point, ServicePointRequest request) {
        point.setName(request.name().trim()); point.setAddress(request.address().trim());
        point.setLatitude(request.latitude()); point.setLongitude(request.longitude());
        point.setContactNumber(request.contactNumber().trim()); point.setServices(request.services()); point.setActive(true);
    }
}
