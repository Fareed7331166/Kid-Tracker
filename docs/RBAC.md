# RBAC & data-access model (Milestone 1)

## Source of truth
- **Role and tenant live in Firebase Auth custom claims**: `{ role, schoolId }`.
- Only Cloud Functions set them (`assignRole`). `users/{uid}.role` is a mirror for display/admin lists; rules never trust it.
- Clients must call `getIdToken(true)` after a role change.

## Changes vs. the original blueprint
| Blueprint | Now | Why |
|---|---|---|
| `students.parentIds[]` | removed | Two sources of truth with `guardianLinks`. Parent access = APPROVED link only. |
| `guardianLinks/{linkId}` random id | `{studentId}_{parentUid}` | Rules can `exists()/get()` a deterministic path; they cannot query. |
| `drivers/{driverId}` + `userId` | `drivers/{uid}` + `assignedRouteId` | Rules resolve "my driver record" and route in one `get()`. |
| — | `trips.audienceParentIds[]` | Set by `startTrip` so parents can query their trips (`array-contains`). |
| — | RTDB `activeTrips/{schoolId}/{vehicleId}` | RTDB rules can't read Firestore. Functions open/close this gate; it holds `tripId`, `driverId`, `viewers/{parentUid}`. |
| `attendance/{attendanceId}` | id = `idempotencyKey` | Duplicate pickup/drop-off becomes a no-op. |

## Who can do what
| Data | Read | Write |
|---|---|---|
| schools | own tenant; super | super (admin edits name/address/contact) |
| users | self; school staff; super | self: name/phone only. Rest: Functions (`createSchoolUser`, `assignRole`) |
| students | staff; approved guardian; driver on route | admin create; admin/TM update; no tenant moves |
| guardianLinks | staff; the parent | Functions (`setGuardianLink`) |
| drivers | staff; the driver | Functions only (`createSchoolUser`, `assignDriver`) |
| vehicles/routes/stops | staff; assigned driver | admin/TM (vehicle.driverId only via `assignDriver`) |
| trips | staff; own driver; audience parents | Functions (`startTrip`/`endTrip`) |
| attendance | staff; recording driver; approved guardian | Functions (`recordAttendance`) |
| RTDB liveLocations | admin/TM; viewer parents — only while gate open | assigned driver, matching tripId, `updatedAt == now` |

Super Admin intentionally has **no** live-location read (data minimisation).

## Screens by role
| Role | Mobile | Web |
|---|---|---|
| SUPER_ADMIN | "Use the web portal" | Schools |
| SCHOOL_ADMIN | "Use the web portal" | All school pages, all forms |
| TRANSPORT_MANAGER | "Use the web portal" | All pages; forms for buses, routes, stops, assignments, student routes |
| SCHOOL_STAFF | "Use the web portal" | All pages, read-only |
| DRIVER | Driver home | "Use the app" |
| PARENT | Children + live tracking | "Use the app" |
| no/unknown role | Blocked + Check again | Blocked + Check again |
