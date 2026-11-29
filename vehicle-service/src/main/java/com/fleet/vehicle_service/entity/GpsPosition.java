package com.fleet.vehicle_service.entity;

import java.time.Instant;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Entity
@Table(name = "vehicle_gps_positions", indexes = @Index(name = "idx_gps_vehicle_recorded", columnList = "vehicle_id,recorded_at"))
public class GpsPosition {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @NotNull @Column(name = "vehicle_id", nullable = false) private Long vehicleId;
    @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") @Column(nullable = false) private Double latitude;
    @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") @Column(nullable = false) private Double longitude;
    @NotBlank @Column(nullable = false, length = 32) private String source;
    @Column(name = "recorded_at", nullable = false) private Instant recordedAt;
    @PrePersist void stamp() { if (recordedAt == null) recordedAt = Instant.now(); }
    public Long getId() { return id; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long value) { vehicleId = value; }
    public Double getLatitude() { return latitude; }
    public void setLatitude(Double value) { latitude = value; }
    public Double getLongitude() { return longitude; }
    public void setLongitude(Double value) { longitude = value; }
    public String getSource() { return source; }
    public void setSource(String value) { source = value; }
    public Instant getRecordedAt() { return recordedAt; }
}
