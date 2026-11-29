-- Additive feature tables only. No existing fleet tables or records are modified.
CREATE TABLE IF NOT EXISTS vehicle_gps_positions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    vehicle_id BIGINT NOT NULL,
    latitude DOUBLE NOT NULL,
    longitude DOUBLE NOT NULL,
    source VARCHAR(32) NOT NULL,
    recorded_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_gps_vehicle_recorded (vehicle_id, recorded_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS service_points (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(120) NOT NULL,
    address VARCHAR(500) NOT NULL,
    latitude DOUBLE NOT NULL,
    longitude DOUBLE NOT NULL,
    contact_number VARCHAR(40) NOT NULL,
    available_services TEXT NOT NULL,
    active BIT(1) NOT NULL DEFAULT b'1',
    PRIMARY KEY (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS breakdown_reports (
    id BIGINT NOT NULL AUTO_INCREMENT,
    trip_id BIGINT NOT NULL,
    vehicle_id BIGINT NOT NULL,
    issue_type VARCHAR(40) NOT NULL,
    description VARCHAR(1000) NULL,
    reported_by VARCHAR(120) NOT NULL,
    vehicle_latitude DOUBLE NULL,
    vehicle_longitude DOUBLE NULL,
    gps_source VARCHAR(32) NULL,
    gps_recorded_at TIMESTAMP(6) NULL,
    service_point_id BIGINT NULL,
    service_point_name VARCHAR(120) NULL,
    service_point_address VARCHAR(500) NULL,
    service_point_contact VARCHAR(40) NULL,
    service_point_latitude DOUBLE NULL,
    service_point_longitude DOUBLE NULL,
    distance_km DOUBLE NULL,
    recommendation_status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_breakdown_trip_created (trip_id, created_at)
) ENGINE=InnoDB;
