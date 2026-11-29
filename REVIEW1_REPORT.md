# Review 1 Project Audit

Audit date: 2026-11-28. This report reflects the files present in this checkout and commands executed during this review. No prior health report was present in the workspace.

## Rubric evaluation

| Category | Max | Current verified implementation | Missing requirements | Changes implemented | Test evidence | Remaining issues | Readiness |
|---|---:|---|---|---|---|---|---:|
| Microservices and discovery | 10 | Six Spring Boot projects; Eureka server and clients; Gateway has four `lb://` routes; Feign clients call Vehicle Service. Live Eureka accepted `API-GATEWAY` registration. | Full backend route behavior was not verified because database-backed services were not started. `/vehicles` matched Gateway but returned 500 with no Vehicle Service instance. | No routing config changes needed. | Registry and Gateway contexts passed; live registry returned 200 and runtime log confirmed Gateway registration 204/UP. | Start database services after safe schema review and verify routed CRUD calls. | 7/10 |
| REST APIs and HTTP | 10 | CRUD endpoints, validation, 201 create, 204 delete, explicit 404/409; shared exception response `{status,error,message}` handles status, validation, parse, and unexpected errors. Trip DELETE now removes non-active records and releases its reservation; active trip delete returns 409. | Endpoint behavior against database-backed services is not runtime tested. Successful responses remain entity/list based rather than one envelope. | Added consistent exception handlers, trip date-range and mileage validation, and safe trip deletion. | Source compiled and packaged offline. Registry/Gateway tests pass; no DB domain tests ran. | Exercise APIs after schema verification; consider DTOs for partial-update validation. | 7/10 |
| Security | 10 | BCrypt; JWT role claim; service filters map role to `ROLE_*`; only `ADMIN` can DELETE vehicles/trips/maintenance; 401/403 bodies standardized. Registrations always create `USER`; login reads role from persisted User. | Gateway relies on downstream authentication. No live 401/403 calls executed. ADMIN provisioning must be controlled outside public registration. | Added role claims, authorities, delete policies and 403 handlers. | Auth JWT unit test: 2 passed, covering ADMIN normalization and default USER. Policy is source-verified, not live-verified. | Exercise access policy through Gateway and direct service ports. | 8/10 |
| Database and CRUD | 10 | Four JPA/MySQL services; repositories; table mappings; transaction annotations on maintenance and trip writes; scalar IDs preserve service boundaries. | Live MySQL, schema, FK constraints, persistence and transaction behavior remain unverified. Remote vehicle updates cannot join a local JPA transaction; compensation is best-effort, not distributed atomicity. | Added local transactions to trip write operations; no DB changes. | Static mapping/controller review. Database tests were not run because `ddl-auto=update` can alter schema. | Inspect schema read-only; review constraints; consider an outbox/saga if stronger cross-service consistency is needed. | 5/10 |
| Team and code management | 10 | `.gitignore` exists and the README documents modules and run commands. | This checkout is not inside a Git work tree; no branch, commit, author, contribution or conflict history can be inspected. No team responsibility document was found. | Documented exact evidence steps below. | `git status` and `git log` both returned “not a git repository”. | Initialize/restore shared Git repository and record genuine contributions and review history. | 1/10 |
| **Total** | **50** |  |  |  |  |  | **28/50** |

Scores are readiness estimates based only on the evidence available here, not a prediction of an evaluator's marks.

## Architecture

The browser sends API requests to the Gateway. The Gateway resolves backend instances through Eureka. Auth issues JWTs; the other APIs validate them independently. Trip and Maintenance use OpenFeign to call Vehicle Service for vehicle lookup and availability transitions. Each data service connects to the shared MySQL database using environment configuration.

```mermaid
flowchart LR
  UI[React frontend :5173] -->|HTTP + Bearer JWT| GW[API Gateway :8080]
  GW -->|Eureka load balanced routes| AUTH[Auth Service :8084]
  GW --> VEH[Vehicle Service :8081]
  GW --> TRIP[Trip Service :8083]
  GW --> MAIN[Maintenance Service :8082]
  REG[Eureka Registry :8761] -. registration and discovery .-> GW
  REG -.-> AUTH
  REG -.-> VEH
  REG -.-> TRIP
  REG -.-> MAIN
  TRIP -->|Feign + forwarded bearer token| VEH
  MAIN -->|Feign + forwarded bearer token| VEH
  AUTH --> DB[(MySQL fleet_management)]
  VEH --> DB
  TRIP --> DB
  MAIN --> DB
```

## Endpoint inventory

All paths are routed through `http://localhost:8080`. Except register and login, APIs require `Authorization: Bearer <token>`.

| Service | Method and path | Purpose |
|---|---|---|
| Auth | `POST /auth/register` | Create user; returns 201 and token |
| Auth | `POST /auth/login` | Authenticate and issue token |
| Auth | `GET /auth/me` | Current username |
| Vehicles | `GET /vehicles` | List with optional `search`, `type`, `status` |
| Vehicles | `POST /vehicles` | Create |
| Vehicles | `GET /vehicles/{id}` | Read |
| Vehicles | `PUT /vehicles/{id}` | Update details |
| Vehicles | `PUT /vehicles/{id}/availability` | Compare-and-transition availability |
| Vehicles | `DELETE /vehicles/{id}` | Delete available vehicle |
| Trips | `GET /trips` | List with optional `search`, `status` |
| Trips | `POST /trips` | Create |
| Trips | `GET /trips/{id}` | Read |
| Trips | `PUT /trips/{id}` | Update |
| Trips | `PUT /trips/{id}/assign` | Assign vehicle and driver |
| Trips | `PUT /trips/{id}/status` | Change status |
| Trips | `PUT /trips/{id}/progress` | Update progress |
| Trips | `GET /trips/vehicle/{id}` | Feign-backed vehicle lookup |
| Trips | `DELETE /trips/{id}` | Delete |
| Maintenance | `GET /maintenance` | List with optional `search`, `status` |
| Maintenance | `POST /maintenance` | Create/schedule |
| Maintenance | `GET /maintenance/{id}` | Read |
| Maintenance | `GET /maintenance/vehicles/{vehicleId}/maintenance-history` | Vehicle history |
| Maintenance | `PUT /maintenance/{id}` | Update |
| Maintenance | `DELETE /maintenance/{id}` | Delete |

## JWT flow and current authorization limit

```mermaid
sequenceDiagram
  participant U as User / Frontend
  participant G as Gateway
  participant A as Auth Service
  participant S as Resource Service
  U->>G: POST /auth/login (username, password)
  G->>A: Route by Eureka
  A->>A: BCrypt password match
  A-->>U: Signed JWT (1 hour)
  U->>G: Request + Authorization: Bearer token
  G->>S: Route request
  S->>S: Verify signature and expiration
  S-->>U: Protected resource response
```

Registration hashes passwords with BCrypt and always creates the `USER` role. Login reads the persisted role and signs it into the JWT. Resource services verify signatures and map the role to a Spring `ROLE_*` authority. `ADMIN` is required for DELETE on vehicles, trips and maintenance; ordinary authenticated users can read and perform other writes. Public registration cannot self-assign elevated roles. Gateway passes bearer tokens downstream; services enforce them.

## Database entity map

The services use scalar foreign-key-like identifiers; no JPA relationship annotations were found for the fleet domain.

```mermaid
erDiagram
  USERS {
    BIGINT id PK
    VARCHAR username
    VARCHAR password
    VARCHAR role
  }
  VEHICLES {
    BIGINT id PK
    VARCHAR vehicle_number
    VARCHAR vehicle_type
    VARCHAR model
    VARCHAR status
    VARCHAR driver_name
    VARCHAR current_location
    DOUBLE current_mileage
  }
  TRIPS {
    BIGINT id PK
    VARCHAR source
    VARCHAR destination
    BIGINT vehicle_id
    VARCHAR driver_name
    VARCHAR status
    DATETIME start_time
    DATETIME end_time
    INT progress
  }
  MAINTENANCE_RECORDS {
    BIGINT id PK
    BIGINT vehicle_id
    VARCHAR maintenance_type
    VARCHAR description
    VARCHAR status
    DATE maintenance_date
    DECIMAL cost
    DOUBLE odometer
    DOUBLE next_service_mileage
  }
  VEHICLES ||--o{ TRIPS : vehicle_id_reference
  VEHICLES ||--o{ MAINTENANCE_RECORDS : vehicle_id_reference
```

The diagram expresses intended ID references from service logic, not database constraints verified against a live schema. These are scalar references across service-owned entities, not JPA `@ManyToOne` relationships. Trip assignment and maintenance transitions use Feign calls plus conditional availability updates. A local trip/maintenance transaction cannot make the remote Vehicle Service update atomic; compensation can still require reconciliation if it fails.

## Test and verification record

- Frontend production build: `npm.cmd run build` — passed with Vite 6.4.6; emitted a bundle-size advisory for the main JavaScript chunk.
- Backend packages: all six modules packaged with Maven offline from `C:\Users\HARSHU\.m2\repository` (`-o`; tests skipped for package runs). Spring Boot parent 4.1.1, Spring Cloud BOM 2025.1.3, JJWT 0.12.6 and MySQL connector artifacts were present; no required download was missing for these package runs. The initial default cache path `C:\.m2\repository` was not writable. Maven `clean` failed while resolving/deleting module `target`, so clean builds are not verified.
- Backend automated tests: Service Registry 1/1 passed; API Gateway 2/2 passed; Auth `JwtServiceTest` 2/2 passed. Vehicle, Trip and Maintenance context tests were not run because they may connect to MySQL and Hibernate is configured for `ddl-auto=update`.
- Eureka and Gateway runtime: started Registry and Gateway from packaged JARs. Registry `/eureka/apps` responded 200; Gateway logs confirmed `API-GATEWAY` registered UP (204). `GET /vehicles` reached Gateway but returned 500 because Vehicle Service was not running, so successful load-balanced forwarding is unverified. The temporary Registry/Gateway processes were stopped after the check.
- MySQL: configuration keys are set, but values were not displayed. No connection or schema inspection was attempted. No database writes or migrations were made.
- API endpoint tests: not run.

## Git and team evidence

The project directory has no `.git` metadata. Both `git status --short --branch` and `git log -5 --oneline --decorate` failed with “not a git repository”. No team responsibility document was found. Do not present the following as completed evidence; use them after restoring or creating the team's real shared repository:

1. Have each contributor set their own Git author identity and commit only their own reviewed work.
2. Create a shared remote and named branches (for example `main` plus short-lived `feature/...` branches).
3. Require pull requests with review notes; preserve merge commits or squash commits with contributor attribution as the course requires.
4. Capture `git status --short --branch`, `git log --oneline --decorate --graph --all`, `git shortlog -sne --all`, and merged pull request links/screenshots as evidence.
5. Record a truthful responsibility matrix agreed by the team, with module/task, contributor, and commit/PR references. Never infer contribution from code ownership alone.

## Safe verification sequence and run commands

Before database-backed startup, inspect the existing `fleet_management` schema using a read-only database account or read-only SQL session. Confirm the tables and columns against the entity mappings. Do not run schema update or migrations until the existing schema has been reviewed and backed up. Keep the existing `FLEET_DB_PASSWORD` unchanged. Do not print environment variable values.

Use Java 21, Node.js/npm, MySQL and the existing four environment variables described in `README.md`. Run each command in a separate PowerShell terminal from the project root, in order:

```powershell
Set-Location .\service-registry; .\mvnw.cmd spring-boot:run
Set-Location .\auth-service; .\mvnw.cmd spring-boot:run
Set-Location .\vehicle-service; .\mvnw.cmd spring-boot:run
Set-Location .\maintenance-service; .\mvnw.cmd spring-boot:run
Set-Location .\trip-service; .\mvnw.cmd spring-boot:run
Set-Location .\api-gateway; .\mvnw.cmd spring-boot:run
Set-Location .\frontend; npm ci; npm run dev
```

The commands above are documented run instructions, not a successful runtime claim. Verify `http://localhost:8761`, then use the route inventory above through `http://localhost:8080`. For non-destructive build verification, run `npm.cmd run build` in `frontend` and `.\mvnw.cmd -DskipTests package` in each backend module after Maven Central or a populated Maven cache is available. Only run DB context tests after schema review because of `ddl-auto=update`.

## Viva preparation

1. **Why use Eureka?** Services register under application names; clients and the Gateway resolve instances dynamically rather than hard-coding each service address.
2. **What does the Gateway do?** It provides one browser-facing entry point and routes paths to backend services using service discovery.
3. **How is a password protected?** Auth Service stores a BCrypt hash and compares login credentials with the password encoder.
4. **How is a JWT checked?** Resource services verify the signature using the configured shared key and parse signed claims, including expiration.
5. **How is authorization separated by role?** JWTs carry the persisted role; resource services map it to Spring authorities and require `ADMIN` for delete operations.
6. **How does a trip reserve a vehicle?** Trip Service calls Vehicle Service through Feign and uses compare-and-transition availability updates to prevent conflicting assignments.
7. **How does maintenance affect availability?** In-progress records request an `Under Maintenance` transition; completing or deleting the last in-progress record attempts to restore availability.
8. **Why are vehicle IDs scalar fields?** Services keep separate persistence models and communicate through APIs; this avoids cross-service database entity coupling. The current schema-level FK constraints still need verification.
9. **How were the latest database tests made safe?** They and the restarted services used `ddl-auto=validate`, so Hibernate checked mappings without applying schema updates.
10. **What evidence is needed for team contribution marks?** Real commits, author attribution, branches, reviewed merges, and task ownership records from the shared repository.

## Full-stack validation update (2026-11-28)

This section supersedes earlier runtime and registration notes above where the results differ.

- **Confirmed registration failure:** read-only inspection of `fleet_management.users` found `name` and `email` are `NOT NULL`; `email` is unique; `username` is nullable and has no unique index. The previous `User` mapping and frontend payload omitted `name` and `email`, causing MySQL to reject registration inserts and the generic exception handler to return 500.
- **Fix:** Auth maps the existing `name` and `email` columns. Registration now requires and sends both fields, normalizes email, checks existing username/email values, and translates database duplicate-key exceptions to 409. Login still sends only username/password. The response is a public DTO with token/username/role; it does not return the password hash. No schema or data changes were made.
- **CORS:** only API Gateway now configures CORS. A live preflight to `/auth/register` from `http://localhost:5173` returned 200 and the expected origin/method headers.
- **Database:** schema and indexes were inspected with read-only information-schema queries. Auth, Vehicle, Trip and Maintenance context tests passed while explicitly overriding `ddl-auto=validate`; the four running JARs also started with `ddl-auto=validate`. No Hibernate schema updates ran.
- **Builds:** all six backend modules packaged successfully offline from the existing Maven cache. The frontend production build passed (Vite emitted only its main-chunk-size advisory).
- **Tests:** Service Registry 1/1, Gateway 2/2, Auth 7/7, Vehicle 1/1, Trip 1/1, Maintenance 1/1 — 13 total, all passed. Database-backed context tests used `validate`, and the registry test uses no DB.
- **Live runtime:** Eureka returned 200 and listed API-GATEWAY, AUTH-SERVICE, VEHICLE-SERVICE, TRIP-SERVICE and MAINTENANCE-SERVICE as UP on their configured ports. Frontend returned 200. Each protected Gateway GET returned 401 without a bearer token, as expected. With a short-lived synthetic signed USER token held only in memory, read-only GETs to `/auth/me`, `/vehicles`, `/trips`, and `/maintenance` each returned 200; response contents were not printed. An incomplete registration request returned 400 before any database insert.
- **User creation/login:** no live registration or login was attempted, to avoid adding a persistent test account and because no real user credentials were provided. Controller/JWT tests cover registration success, duplicate username/email, duplicate-key handling, password hashing, response secrecy, and token behavior.
- **Running state:** Eureka, Auth, Vehicle, Trip, Maintenance, Gateway and Vite were left running. Auth/Vehicle/Trip/Maintenance were restarted from the new JARs with schema validation enabled. Maven’s temporary local settings and read-only/API smoke scripts were removed after use.
- **Remaining data constraint:** the existing database does not enforce a unique username index. Sequential duplicate username attempts return 409 via the application check; cross-instance concurrent duplicate username inserts cannot be guaranteed without a reviewed additive unique constraint. Existing email uniqueness is enforced by the database and mapped to 409.
- **Git:** this checkout is initialized on `main` with one initial commit (`411464f`). That is genuine repository evidence, but it does not establish individual team contributions or branch/merge history.

### Safe restart commands for the verified configuration

Run each command from the repository root in a separate PowerShell terminal. The `validate` override prevents Hibernate from changing the existing schema.

```powershell
java -jar .\service-registry\target\service-registry-0.0.1-SNAPSHOT.jar
java -jar .\auth-service\target\auth-service-0.0.1-SNAPSHOT.jar --spring.jpa.hibernate.ddl-auto=validate --spring.jpa.show-sql=false
java -jar .\vehicle-service\target\vehicle-service-0.0.1-SNAPSHOT.jar --spring.jpa.hibernate.ddl-auto=validate --spring.jpa.show-sql=false
java -jar .\trip-service\target\trip-service-0.0.1-SNAPSHOT.jar --spring.jpa.hibernate.ddl-auto=validate --spring.jpa.show-sql=false
java -jar .\maintenance-service\target\maintenance-service-0.0.1-SNAPSHOT.jar --spring.jpa.hibernate.ddl-auto=validate --spring.jpa.show-sql=false
java -jar .\api-gateway\target\api-gateway-0.0.1-SNAPSHOT.jar
Push-Location .\frontend; npm.cmd run dev; Pop-Location
```

## Breakdown assistance feature update (2026-11-28)

- **Architecture:** Vehicle Service owns timestamped GPS history and latest-position reads. Maintenance Service owns service point records, active-trip breakdown validation, nearest-point calculation, recommendation snapshots, and breakdown reads. It verifies active trip/vehicle assignment through Trip Service. Existing Gateway path rules already route `/vehicles/**` and `/maintenance/**`, so no extra Gateway route was needed.
- **GPS status:** No vehicle tracker or external GPS feed is integrated. The protected `POST /vehicles/{id}/gps` endpoint accepts positions from an authorized upstream tracker adapter; `source` records the origin. `POST` requires ADMIN. The dashboard explicitly says it uses the latest ingested tracker location and does not simulate coordinates. Missing locations are saved as `GPS_UNAVAILABLE` reports.
- **Recommendation:** active service points are measured from the latest position using the Haversine formula (mean Earth radius 6371.0088 km). The nearest point name, address, contact, coordinates and distance are stored with the report. If no active points exist, the report is saved with `NO_SERVICE_POINTS`.
- **Persistence safety:** after checking `information_schema` and confirming none of the feature table names existed, the create-only migration `database/migrations/V1__breakdown_service_recommendations.sql` added `vehicle_gps_positions`, `service_points` and `breakdown_reports`. It contains only `CREATE TABLE IF NOT EXISTS`; no existing table or record was changed. Vehicle and Maintenance Hibernate settings now use `ddl-auto=validate` so startup will not mutate schema.
- **APIs:** `POST /maintenance/breakdowns`, `GET /maintenance/breakdowns`, `GET/POST /maintenance/service-points`, `PUT/DELETE /maintenance/service-points/{id}`, and `POST/GET /vehicles/{id}/gps` / `GET /vehicles/{id}/gps/latest`. Service point write and GPS ingest operations require ADMIN; reports and reads require JWT authentication. DELETE deactivates a service point rather than removing it.
- **Frontend:** Overview dashboard lets a signed-in user report one of the six supported issue categories against an active trip, shows service points and recent breakdowns, handles request/loading errors, and links to Google Maps directions when both coordinates are present.
- **Verification:** all six backend modules packaged offline; all backend test suites passed (18 tests total, including nearest point, Haversine, missing GPS and missing service point). Frontend `npm run build` passed with Vite's existing >500 KB bundle advisory. Database-backed context tests used Hibernate `validate` and passed against MySQL 8.0.46. Live Gateway GETs for breakdowns and service points returned 200, missing GPS returned 404, a USER GPS-ingest attempt returned 403, and a report against a nonexistent trip returned 404 without writing a report. Eureka listed Gateway, Auth, Vehicle, Trip and Maintenance as registered. No live GPS ingestion or positive report was performed, so real tracker operation and a successful persisted recommendation still require a connected source, registered service point and an active trip.
- **Final verification follow-up:** existing trip data uses `IN_PROGRESS` for an assigned active trip. Breakdown validation initially accepted only `Active`; the backend now normalizes `IN_PROGRESS`, `IN-PROGRESS`, `In Progress` and `Started`, and the dashboard recognizes underscore/hyphen variants. Regression test passed. Current API probes returned 200 with empty service-point/report lists, 404 for missing GPS and invalid trip, 409 for inactive trip, and 403 for USER GPS/service-point writes. No data rows were created for these probes. A successful live recommendation remains unverified because the current trip/vehicle has no test label and no authorized ADMIN session was supplied.
