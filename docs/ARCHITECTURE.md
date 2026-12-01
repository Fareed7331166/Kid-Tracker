# Architecture

## Overview

```mermaid
flowchart LR
  subgraph Phones["Mobile app (KMP)"]
    P[Parent UI]
    D[Driver UI]
    GPS[GPS: Fused / CoreLocation]
  end
  W[Web portal<br/>React]
  subgraph Firebase
    A[Auth<br/>custom claims role + schoolId]
    F[(Firestore<br/>schools, users, students,<br/>trips, attendance…)]
    R[(Realtime DB<br/>activeTrips gate<br/>liveLocations)]
    CF[Cloud Functions<br/>privileged actions]
  end
  D -- startTrip / endTrip / recordAttendance --> CF
  W -- createSchoolUser / assignDriver / setGuardianLink --> CF
  CF --> A & F & R
  GPS --> D -- location every 7–25 s --> R
  R -- live position --> P & W
  F -- children, trips, attendance --> P & D & W
```

## Principles
1. **Claims are identity.** Role and school come from Auth custom claims set only by Functions. Firestore profiles are display data.
2. **Rules are the security boundary.** Every read/write is checked by `firestore.rules` / `database.rules.json`. Hiding a screen is UX only.
3. **Sensitive state changes go through Functions**: roles, accounts, guardian approval, driver assignment, trip start/end, attendance.
4. **Location only during a trip.** RTDB `activeTrips` is a gate that Functions open at start and close at end. Without it, drivers can't write and nobody can read.
5. **Shared logic, native platform edges.** Business rules, data access and most UI are shared Kotlin; maps and GPS are native per OS behind small interfaces. The web portal ports the same tracking rules and tests them against the same cases.

## Mobile layers (`mobile/shared/src/commonMain/kotlin/com/aura/kidtrack`)

| Package | Contains | Depends on |
|---|---|---|
| `domain/model` | Plain data classes, enums, errors | nothing |
| `domain/repository` | Interfaces (Auth, Tracking, Driver, Parent) | model |
| `domain/tracking` | `TrackingPolicy`, `LocationTracker` | model |
| `data/repository` | GitLive Firebase implementations | domain, GitLive |
| `feature/*` | Screens and controllers (auth, app, driver, parent, tracking) | domain (via Koin) |
| `core/di`, `core/theme`, `core/firebase` | Koin module, theme, emulator hookup | — |
| `platform` | expect/actual: time, permissions; iOS bridges | — |

Platform pieces:

| Concern | Android (`androidMain`) | iOS (`iosMain` + Swift) |
|---|---|---|
| Map | maps-compose | GMSMapView via `NativeMapFactory` |
| GPS | FusedLocationProviderClient | CLLocationManager via `NativeLocationSource` |
| Background | Foreground service, type `location` | `UIBackgroundModes=location` |
| Permissions | Activity result launcher | CoreLocation prompt |

## Web (`web-admin/src`)
`auth/` (claims-based session, login) → `app/App.tsx` (routes by role) → `layouts/` → `features/*` pages. Data access is direct Firestore for normal CRUD (rules enforce limits) and callable Functions for privileged actions.

## Key decisions
| Decision | Why |
|---|---|
| Firestore + RTDB | Firestore for records and queries; RTDB for cheap, frequent position updates and `onDisconnect`. |
| RTDB gate (`activeTrips`) | RTDB rules can't read Firestore; the gate carries trip, driver and allowed viewers. |
| Deterministic IDs (`guardianLinks/{student}_{parent}`, `attendance/{trip}_{student}_{type}`) | Rules can `get()` them; retries are idempotent. |
| Offline GPS points are dropped | A queued point would get a new server time and look live. |
| Parents don't see route lines | Other stops are other children's pickup points. |
| Accounts created by school, password set via one-time link | No self-signup path to a child's data. |
