package com.fleet.maintenance_service.dto;

import java.util.List;
import jakarta.validation.constraints.*;

public record ServicePointRequest(@NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 500) String address,
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude,
        @NotBlank @Size(max = 40) String contactNumber,
        @NotEmpty List<@NotBlank @Size(max = 100) String> services) {}
