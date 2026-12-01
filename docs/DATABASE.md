# Data model

All school-owned documents carry `schoolId`. Timestamps are server timestamps.

## Firestore

| Collection / ID | Fields | Written by |
|---|---|---|
| `schools/{auto}` | name, address, contactNumber, status (ACTIVE/SUSPENDED), subscriptionPlan, createdAt, createdBy | `createSchool`; admin may edit name/address/contactNumber |
| `users/{uid}` | name, email, phone, role, schoolId, status, createdBy, createdAt | `createSchoolUser`, `assignRole`; user may edit name/phone |
| `students/{auto}` | schoolId, name, className, section, status, routeId, stopId, **stopName, stopLatitude, stopLongitude** (copied from the stop so parents never read `stops`), photoUrl | admin create; admin/TM update |
| `guardianLinks/{studentId}_{parentUid}` | schoolId, studentId, parentId, relationship, authorizationStatus (PENDING/APPROVED/REVOKED), approvedBy, approvedAt | `setGuardianLink` |
| `drivers/{uid}` | schoolId, userId, name, licenseNumber, assignedVehicleId, assignedRouteId, status | `createSchoolUser`, `assignDriver` |
| `vehicles/{auto}` | schoolId, registrationNumber, capacity, driverId, status | admin/TM (driverId only via `assignDriver`) |
| `routes/{auto}` | schoolId, routeName, status | admin/TM |
| `stops/{auto}` | schoolId, routeId, name, latitude, longitude, sequence | admin/TM |
| `trips/{auto}` | schoolId, vehicleId, routeId, driverId, tripStatus (ACTIVE/COMPLETED), audienceParentIds[], startTime, endTime, endedBy, createdAt | `startTrip`, `endTrip` |
| `attendance/{tripId}_{studentId}_{eventType}` | schoolId, studentId, tripId, eventType (PICKED_UP/DROPPED_OFF), eventTime, recordedBy, idempotencyKey | `recordAttendance` |
| `notificationEvents/{auto}` | schoolId, userId, type, title, body, studentId, tripId, createdAt, readAt | `recordAttendance`; owner may set readAt |

## Realtime Database

```
activeTrips/{schoolId}/{vehicleId}      written only by Functions
  tripId, driverId, startedAt, viewers/{parentUid}: true

liveLocations/{schoolId}/{vehicleId}    written only by the assigned driver while the gate is open
  driverId, tripId, latitude, longitude, speed (km/h), heading (0–359), updatedAt (server), isOnline
```

## Composite indexes (`firebase/firestore.indexes.json`)
- guardianLinks: parentId + authorizationStatus
- trips: schoolId + tripStatus + startTime desc
- trips: schoolId + audienceParentIds (array) + tripStatus
- attendance: schoolId + studentId + eventTime desc

## Query rule
Firestore rules aren't filters: a query must include the constraints the rule checks (usually `schoolId == <my school>`, or `parentId == <my uid>`). Every query in the apps does; copy that pattern when adding new ones.

## Retention (to define before launch)
Live locations are deleted at trip end. Decide how long to keep trips, attendance and notificationEvents, and add a scheduled clean-up Function.
