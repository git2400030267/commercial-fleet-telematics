package com.fleet.trip_service.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import java.util.Map;

@FeignClient(name = "vehicle-service", configuration = com.fleet.trip_service.config.FeignAuthConfig.class)
public interface VehicleClient {

    @GetMapping("/vehicles/{id}")
    Map<String, Object> getVehicle(@PathVariable("id") Long id);

    @PutMapping("/vehicles/{id}/availability")
    Map<String, Object> transitionAvailability(@PathVariable("id") Long id, @RequestBody Map<String, Object> request);
}
