package com.fleet.maintenance_service.entity;

import java.util.Arrays;
import java.util.List;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "service_points")
public class ServicePoint {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @NotBlank @Size(max = 120) @Column(nullable = false, length = 120) private String name;
    @NotBlank @Size(max = 500) @Column(nullable = false, length = 500) private String address;
    @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") @Column(nullable = false) private Double latitude;
    @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") @Column(nullable = false) private Double longitude;
    @NotBlank @Size(max = 40) @Column(name = "contact_number", nullable = false, length = 40) private String contactNumber;
    @NotBlank @Column(name = "available_services", nullable = false, columnDefinition = "TEXT") private String availableServices;
    @Column(nullable = false) private boolean active = true;
    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String value) { name = value; }
    public String getAddress() { return address; }
    public void setAddress(String value) { address = value; }
    public Double getLatitude() { return latitude; }
    public void setLatitude(Double value) { latitude = value; }
    public Double getLongitude() { return longitude; }
    public void setLongitude(Double value) { longitude = value; }
    public String getContactNumber() { return contactNumber; }
    public void setContactNumber(String value) { contactNumber = value; }
    public List<String> getServices() { return availableServices == null || availableServices.isBlank() ? List.of() : Arrays.stream(availableServices.split("\\n")).toList(); }
    public void setServices(List<String> values) { availableServices = values == null ? "" : values.stream().map(String::trim).filter(s -> !s.isBlank()).distinct().collect(java.util.stream.Collectors.joining("\n")); }
    public boolean isActive() { return active; }
    public void setActive(boolean value) { active = value; }
}
