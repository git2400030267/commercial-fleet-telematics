package com.fleet.maintenance_service.entity;

import java.time.Instant;
import jakarta.persistence.*;

@Entity
@Table(name = "breakdown_reports", indexes = @Index(name = "idx_breakdown_trip_created", columnList = "trip_id,created_at"))
public class BreakdownReport {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "trip_id", nullable = false) private Long tripId;
    @Column(name = "vehicle_id", nullable = false) private Long vehicleId;
    @Column(name = "issue_type", nullable = false, length = 40) private String issueType;
    @Column(length = 1000) private String description;
    @Column(name = "reported_by", nullable = false, length = 120) private String reportedBy;
    @Column(name = "vehicle_latitude") private Double vehicleLatitude;
    @Column(name = "vehicle_longitude") private Double vehicleLongitude;
    @Column(name = "gps_source", length = 32) private String gpsSource;
    @Column(name = "gps_recorded_at") private Instant gpsRecordedAt;
    @Column(name = "service_point_id") private Long servicePointId;
    @Column(name = "service_point_name", length = 120) private String servicePointName;
    @Column(name = "service_point_address", length = 500) private String servicePointAddress;
    @Column(name = "service_point_contact", length = 40) private String servicePointContact;
    @Column(name = "service_point_latitude") private Double servicePointLatitude;
    @Column(name = "service_point_longitude") private Double servicePointLongitude;
    @Column(name = "distance_km") private Double distanceKm;
    @Column(name = "recommendation_status", nullable = false, length = 32) private String recommendationStatus;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @PrePersist void stamp() { if (createdAt == null) createdAt = Instant.now(); }
    public Long getId() { return id; }
    public Long getTripId() { return tripId; }
    public void setTripId(Long v) { tripId = v; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long v) { vehicleId = v; }
    public String getIssueType() { return issueType; }
    public void setIssueType(String v) { issueType = v; }
    public String getDescription() { return description; }
    public void setDescription(String v) { description = v; }
    public String getReportedBy() { return reportedBy; }
    public void setReportedBy(String v) { reportedBy = v; }
    public Double getVehicleLatitude() { return vehicleLatitude; }
    public void setVehicleLatitude(Double v) { vehicleLatitude = v; }
    public Double getVehicleLongitude() { return vehicleLongitude; }
    public void setVehicleLongitude(Double v) { vehicleLongitude = v; }
    public String getGpsSource() { return gpsSource; }
    public void setGpsSource(String v) { gpsSource = v; }
    public Instant getGpsRecordedAt() { return gpsRecordedAt; }
    public void setGpsRecordedAt(Instant v) { gpsRecordedAt = v; }
    public Long getServicePointId() { return servicePointId; }
    public void setServicePointId(Long v) { servicePointId = v; }
    public String getServicePointName() { return servicePointName; }
    public void setServicePointName(String v) { servicePointName = v; }
    public String getServicePointAddress() { return servicePointAddress; }
    public void setServicePointAddress(String v) { servicePointAddress = v; }
    public String getServicePointContact() { return servicePointContact; }
    public void setServicePointContact(String v) { servicePointContact = v; }
    public Double getServicePointLatitude() { return servicePointLatitude; }
    public void setServicePointLatitude(Double v) { servicePointLatitude = v; }
    public Double getServicePointLongitude() { return servicePointLongitude; }
    public void setServicePointLongitude(Double v) { servicePointLongitude = v; }
    public Double getDistanceKm() { return distanceKm; }
    public void setDistanceKm(Double v) { distanceKm = v; }
    public String getRecommendationStatus() { return recommendationStatus; }
    public void setRecommendationStatus(String v) { recommendationStatus = v; }
    public Instant getCreatedAt() { return createdAt; }
}
