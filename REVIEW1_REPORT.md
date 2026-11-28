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
5. **What is the current authorization limitation?** Tokens identify a subject, but role claims and role-specific policies are not wired into service authorities yet.
6. **How does a trip reserve a vehicle?** Trip Service calls Vehicle Service through Feign and uses compare-and-transition availability updates to prevent conflicting assignments.
7. **How does maintenance affect availability?** In-progress records request an `Under Maintenance` transition; completing or deleting the last in-progress record attempts to restore availability.
8. **Why are vehicle IDs scalar fields?** Services keep separate persistence models and communicate through APIs; this avoids cross-service database entity coupling. The current schema-level FK constraints still need verification.
9. **Why avoid running JPA tests before schema review?** Hibernate is set to update the schema on startup, and the database must preserve existing data and structure.
10. **What evidence is needed for team contribution marks?** Real commits, author attribution, branches, reviewed merges, and task ownership records from the shared repository.
