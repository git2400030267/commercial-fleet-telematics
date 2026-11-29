package com.fleet.maintenance_service.client;

import java.util.Map;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.fleet.maintenance_service.config.FeignAuthConfig;

@FeignClient(name = "vehicle-service", configuration = FeignAuthConfig.class)
public interface VehicleClient {

    @GetMapping("/vehicles/{id}")
    Map<String, Object> getVehicle(@PathVariable("id") Long id);

    @GetMapping("/vehicles/{id}/gps/latest")
    Map<String, Object> latestGps(@PathVariable("id") Long id);

    @PutMapping("/vehicles/{id}")
    Map<String, Object> updateVehicle(@PathVariable("id") Long id, @RequestBody Map<String, Object> vehicle);

    @PutMapping("/vehicles/{id}/availability")
    Map<String, Object> transitionAvailability(@PathVariable("id") Long id, @RequestBody Map<String, Object> request);
}
