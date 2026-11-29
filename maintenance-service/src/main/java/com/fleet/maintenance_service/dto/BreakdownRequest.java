package com.fleet.maintenance_service.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BreakdownRequest(@NotNull Long tripId, @NotNull Long vehicleId,
        @NotNull IssueType issueType, @Size(max = 1000) String description) {
    public enum IssueType { ENGINE_FAILURE, TYRE_PUNCTURE, OVERHEATING, BATTERY_PROBLEM, ACCIDENT, OTHER }
}
