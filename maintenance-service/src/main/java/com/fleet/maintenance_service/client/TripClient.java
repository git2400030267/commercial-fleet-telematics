package com.fleet.maintenance_service.client;

import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import com.fleet.maintenance_service.config.FeignAuthConfig;

@FeignClient(name = "trip-service", configuration = FeignAuthConfig.class)
public interface TripClient {
    @GetMapping("/trips/{id}") Map<String, Object> getTrip(@PathVariable("id") Long id);
}
