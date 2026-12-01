import { useEffect, useState } from "react";
import { onValue, ref } from "firebase/database";
import { collection, onSnapshot, query, where } from "firebase/firestore";
import { db, realtimeDb } from "../../services/firebase/firebase";
import { freshness, type Freshness, type LiveLocation } from "./trackingPolicy";

export type ActiveTrip = { tripId: string; schoolId: string; vehicleId: string; routeId: string; driverId: string };

/** Staff: all active trips in their school. */
export function useActiveTrips(schoolId: string | null) {
  const [trips, setTrips] = useState<ActiveTrip[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    if (!schoolId) return;
    const q = query(collection(db, "trips"), where("schoolId", "==", schoolId), where("tripStatus", "==", "ACTIVE"));
    return onSnapshot(
      q,
      (snap) => setTrips(snap.docs.map((d) => ({ tripId: d.id, ...(d.data() as Omit<ActiveTrip, "tripId">) }))),
      (e) => setError(e.message),
    );
  }, [schoolId]);
  return { trips, error };
}

export type LiveTripState =
  | { kind: "waiting" }
  | { kind: "live"; location: LiveLocation; freshness: Freshness; ageSeconds: number; serverNow: number };

/** Same pipeline as ParentTrackingController: RTDB position + server clock offset + 5 s ticker. */
export function useLiveTrip(trip: ActiveTrip | null): LiveTripState {
  const [location, setLocation] = useState<LiveLocation | null>(null);
  const [offset, setOffset] = useState(0);
  const [tick, setTick] = useState(() => Date.now());

  useEffect(() => onValue(ref(realtimeDb, ".info/serverTimeOffset"), (s) => setOffset(Number(s.val()) || 0)), []);
  useEffect(() => {
    const id = window.setInterval(() => setTick(Date.now()), 5_000);
    return () => window.clearInterval(id);
  }, []);
  useEffect(() => {
    setLocation(null);
    if (!trip) return;
    return onValue(
      ref(realtimeDb, `liveLocations/${trip.schoolId}/${trip.vehicleId}`),
      (s) => {
        const v = s.val();
        setLocation(
          v
            ? {
                driverId: v.driverId, tripId: v.tripId,
                point: { latitude: v.latitude, longitude: v.longitude },
                speedKmh: v.speed ?? null, headingDeg: v.heading ?? null,
                updatedAtMillis: v.updatedAt, isOnline: !!v.isOnline,
              }
            : null,
        );
      },
      () => setLocation(null), // gate closed → rules deny → no position
    );
  }, [trip?.schoolId, trip?.vehicleId]);

  if (!trip || !location || location.tripId !== trip.tripId) return { kind: "waiting" };
  const serverNow = tick + offset;
  return {
    kind: "live",
    location,
    freshness: freshness(location, serverNow),
    ageSeconds: Math.floor(Math.max(0, serverNow - location.updatedAtMillis) / 1000),
    serverNow,
  };
}
