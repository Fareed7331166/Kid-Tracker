# Active trip & live tracking

## Flow
1. Driver taps **Start trip** → `startTrip` Function validates driver/vehicle/route, creates `trips/{id}` (ACTIVE, `audienceParentIds`) and opens RTDB `activeTrips/{school}/{vehicle}`.
2. Driver phone runs `TripLocationPublisher` (Android foreground service / iOS background location) and writes `liveLocations/{school}/{vehicle}` with server time. Offline fixes are **dropped**, not queued. `onDisconnect` sets `isOnline=false`.
3. Parent app and web portal listen to that node; rules allow it only while the gate is open and only for approved viewers / staff.
4. **End trip** → GPS stops first, then `endTrip` deletes the gate and the live node. Further driver writes are denied and the publisher stops itself.

## One behaviour, three implementations
| Behaviour | Shared rule | Android | iOS | Web |
|---|---|---|---|---|
| Freshness (Live ≤30 s, Delayed ≤120 s, Stale, Offline) | `TrackingPolicy.freshness` | shared | shared | `trackingPolicy.ts` port |
| Server-clock correction | `.info/serverTimeOffset` | shared | shared | `useLiveTrip` |
| ETA (straight line ×1.3, min 15 km/h, hidden when stale) | `TrackingPolicy.etaMinutes` | shared | shared | port |
| Publish interval (7 s moving / 25 s stopped, drop >100 m accuracy) | `TrackingPolicy.shouldPublish` | shared | shared | n/a (web doesn't publish) |
| Bus glyph rotated by heading, faded when stale/offline | `TripMapModel.isFaded` | Canvas bitmap | UIGraphicsImageRenderer | inline SVG |
| Child stop yellow, other stops blue | `MapStop.highlighted` | marker hue | `markerImage(with:)` | `Pin` |
| Route line (staff/driver only) | `routePath` | maps-compose Polyline | GMSPolyline | `google.maps.Polyline` |
| Follow bus until user pans/zooms; Center button | `followVehicle` + `onUserGesture` | `CameraMoveStartedReason.GESTURE` | `willMove gesture:` | `onDragstart` / non-programmatic zoom |
| GPS source | `LocationTracker` | FusedLocationProvider | CLLocationManager | — |
| Background | `TripServiceLauncher` | foreground service, type=location | UIBackgroundModes=location | — |

Kotlin and TS policy tests use the same cases (`TrackingPolicyTest.kt`, `trackingPolicy.test.ts`).

## Privacy choices
- Parents never get the route line or other stops (those are other children's pickup points). They see the bus and their child's stop only.
- Student docs carry `stopName/stopLatitude/stopLongitude` so parents don't need read access to `stops`.
- Location is written only between start and end; nothing is written when no trip is active.

## Known limits (M1)
- ETA is a straight-line estimate, labelled "about". Road-based ETA (Routes API) is a later milestone.
- Web route line joins stops with straight segments.
