# Cloud Functions (callable)

Region `asia-south1`. Call with the Firebase SDK's `httpsCallable` (web) or GitLive `functions.httpsCallable(name).invoke(data)` (Kotlin). Every call requires a signed-in user with a role claim. Errors use standard codes: `unauthenticated`, `permission-denied`, `invalid-argument`, `not-found`, `already-exists`, `failed-precondition`.

| Function | Caller | Input | Returns | Effect |
|---|---|---|---|---|
| `createSchool` | SUPER_ADMIN | name, address?, contactNumber?, subscriptionPlan? | { schoolId } | Creates an ACTIVE school |
| `createSchoolUser` | SUPER_ADMIN (any school role) · SCHOOL_ADMIN (TM, DRIVER, PARENT, STAFF in own school) | email, name, phone?, role, schoolId, licenseNumber? | { uid, setupLink } | Auth user + claims + `users` doc (+ `drivers` doc). `setupLink` lets the person set a password once |
| `assignRole` | SUPER_ADMIN · SCHOOL_ADMIN (non-admin roles, own school) | uid, role, schoolId | { ok } | Changes claims of an existing user. User must refresh token |
| `setGuardianLink` | SCHOOL_ADMIN | studentId, parentId, relationship?, status (APPROVED/REVOKED) | { ok, status } | Creates/updates `guardianLinks/{student}_{parent}` |
| `assignDriver` | SCHOOL_ADMIN, TRANSPORT_MANAGER | driverId, vehicleId, routeId | { ok } | Sets driver ↔ vehicle ↔ route, clears previous pairings. Refused during an active trip |
| `startTrip` | DRIVER | — | { tripId, schoolId, vehicleId, routeId, driverId } | Validates assignment, creates ACTIVE trip, opens RTDB gate with approved parents as viewers |
| `endTrip` | the trip's DRIVER · SCHOOL_ADMIN · TRANSPORT_MANAGER | tripId | { ok } | Completes trip (idempotent), removes gate and live location |
| `recordAttendance` | DRIVER on that trip | tripId, studentId, eventType (PICKED_UP/DROPPED_OFF) | { attendanceId, created } | Writes once; drop-off requires pickup; creates `notificationEvents` for approved parents |

Example (web):
```ts
import { callable } from "./services/firebase/firebase";
const assignDriver = callable<{ driverId: string; vehicleId: string; routeId: string }, { ok: boolean }>("assignDriver");
await assignDriver({ driverId, vehicleId, routeId });
```
