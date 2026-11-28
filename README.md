# LogiFleet Commercial Fleet Telematics

Fleet operations application with a React/Vite frontend and six Spring Boot services. Browser requests go through the API Gateway; services use Eureka discovery, and the trip service calls the vehicle service with OpenFeign.

## Modules and ports

| Module | Port | Purpose |
| --- | ---: | --- |
| `api-gateway` | 8080 | Routes `/auth/**`, `/vehicles/**`, `/trips/**`, and `/maintenance/**`; handles browser CORS |
| `service-registry` | 8761 | Eureka service discovery |
| `auth-service` | 8084 | Registration, login, and JWT issuance |
| `vehicle-service` | 8081 | Vehicle CRUD and availability |
| `maintenance-service` | 8082 | Maintenance CRUD and vehicle history |
| `trip-service` | 8083 | Trip CRUD, assignment, status, progress, and vehicle lookup |
| `frontend` | 5173 | React/Vite fleet console |

## Requirements and configuration

- Java 21.
- Node.js and npm.
- MySQL with the existing `fleet_management` database.
- The existing Windows environment variables `FLEET_DB_URL`, `FLEET_DB_USERNAME`, `FLEET_DB_PASSWORD`, and `FLEET_JWT_SECRET_B64`.

The database URL must point to the existing `fleet_management` schema. Do not put credentials in this repository. All four database-backed services read the database variables from the process environment; all JWT-enabled services must receive the same Base64-encoded key.

Hibernate is configured with `ddl-auto=update`; it does not drop tables, but it can add missing tables or columns. The entity mappings use the existing populated tables `users`, `vehicles`, `trips`, and `maintenance_records`. The current schema contains empty singular tables (`vehicle`, `trip`, and `maintenance`) alongside the populated plural tables; the services now target the populated tables. Startup may add nullable `current_mileage` to `vehicles`, `progress` to `trips`, and `odometer`/`next_service_mileage` to `maintenance_records`. No rows or tables are copied, renamed, or deleted.

## Start the application on Windows PowerShell

Ensure the four existing environment variables are configured for your Windows user or system before opening terminals. Start each backend in a separate PowerShell terminal from the project root, in this order:
If an older copy of a service is already listening on a required port, stop that service from its original terminal first; rebuilding the JAR does not replace a running process.

```powershell
Set-Location .\service-registry
.\mvnw.cmd spring-boot:run
```

```powershell
Set-Location .\auth-service
.\mvnw.cmd spring-boot:run
```

```powershell
Set-Location .\vehicle-service
.\mvnw.cmd spring-boot:run
```

```powershell
Set-Location .\maintenance-service
.\mvnw.cmd spring-boot:run
```

```powershell
Set-Location .\trip-service
.\mvnw.cmd spring-boot:run
```

```powershell
Set-Location .\api-gateway
.\mvnw.cmd spring-boot:run
```

Then start the frontend in another terminal:

```powershell
Set-Location .\frontend
npm ci
npm run dev
```

Open `http://localhost:5173`. The frontend calls `http://localhost:8080` by default; override this with `VITE_API_BASE_URL` when running Vite if required. The API Gateway accepts the frontend origin `http://localhost:5173`, including `OPTIONS` preflight requests, and forwards the existing routes to Eureka services.

## Build and tests

From the project root, build all backend modules without connecting to MySQL:

```powershell
$modules = @('api-gateway', 'service-registry', 'auth-service', 'vehicle-service', 'trip-service', 'maintenance-service')
foreach ($module in $modules) {
    Push-Location $module
    try {
        .\mvnw.cmd -DskipTests package
        if ($LASTEXITCODE -ne 0) { throw "Build failed: $module" }
    } finally {
        Pop-Location
    }
}
Push-Location .\frontend
try { npm run build } finally { Pop-Location }
```

The API Gateway test suite includes an `OPTIONS` preflight test for registration. Service context tests connect to the configured MySQL database and Hibernate may apply additive schema updates, so run those tests only after reviewing the schema impact and ensuring a backup is available.

## HTTP API

All routes below are available through `http://localhost:8080`. Except registration and login, send `Authorization: Bearer <token>`.

### Authentication

| Method | Path | Request |
| --- | --- | --- |
| `POST` | `/auth/register` | `{"username":"operator","password":"at-least-8-chars"}`; responds `201` with `{ "token", "username" }` |
| `POST` | `/auth/login` | Same username/password shape; responds with `{ "token", "username" }` |
| `GET` | `/auth/me` | Returns the authenticated username |

Passwords are stored using BCrypt. Registration rejects usernames shorter than 3 characters, passwords shorter than 8 characters, and an already-registered username.

### Vehicles

| Method | Path | Purpose |
| --- | --- | --- |
| `GET` | `/vehicles` | List; optional `search`, `type`, and `status` query filters |
| `POST` | `/vehicles` | Create; required `vehicleNumber`; status defaults to `Available` |
| `GET` | `/vehicles/{id}` | Read one vehicle |
| `PUT` | `/vehicles/{id}` | Update vehicle details and availability |
| `DELETE` | `/vehicles/{id}` | Delete one vehicle |

Vehicle JSON fields: `vehicleNumber`, `vehicleType`, `model`, `status`, `driverName`, `location`, and `currentMileage`.

### Trips

| Method | Path | Purpose |
| --- | --- | --- |
| `GET` | `/trips` | List; optional `search` and `status` query filters |
| `POST` | `/trips` | Create a trip; status defaults to `Planned`, progress to `0` |
| `GET` | `/trips/{id}` | Read one trip |
| `PUT` | `/trips/{id}` | Update route, assignment, status, dates, and progress |
| `PUT` | `/trips/{id}/assign` | Assign `vehicleId` and `driverName`; vehicle must be available |
| `PUT` | `/trips/{id}/status` | Set status with `{"status":"Active"}` |
| `PUT` | `/trips/{id}/progress` | Set progress with `{"progress":50}`; valid range is 0–100 |
| `GET` | `/trips/vehicle/{id}` | Read a vehicle through the trip service's Feign client |
| `DELETE` | `/trips/{id}` | Delete one trip |

Trip JSON fields: `source`, `destination`, `driverName`, `vehicleId`, `status`, `startDate`, `endDate`, and `progress`. Trip dates use ISO local date-time values (`yyyy-MM-dd'T'HH:mm`), matching the existing `DATETIME` columns.

### Maintenance

| Method | Path | Purpose |
| --- | --- | --- |
| `GET` | `/maintenance` | List; optional `search` and `status` query filters |
| `POST` | `/maintenance` | Create/schedule a maintenance record |
| `GET` | `/maintenance/{id}` | Read one record |
| `GET` | `/maintenance/vehicles/{vehicleId}/maintenance-history` | Read a vehicle's maintenance history |
| `PUT` | `/maintenance/{id}` | Update a maintenance record |
| `DELETE` | `/maintenance/{id}` | Delete one record |

Maintenance JSON fields: `vehicleId`, `maintenanceType`, `description`, `status`, `maintenanceDate`, `cost`, `odometer`, and `nextServiceMileage`.
Maintenance dates use ISO calendar dates (`yyyy-MM-dd`). When a record enters `In Progress`, Maintenance Service validates and marks the vehicle `Under Maintenance` through Eureka/OpenFeign. Completing or deleting an in-progress record restores `Available` only when no other in-progress maintenance exists; scheduled work does not change availability.

Validation errors return `400`; missing/invalid authentication returns `401`; missing resources return `404`; duplicate registrations and unavailable vehicle assignments return `409`. The frontend displays API errors and loading states in the relevant view.
