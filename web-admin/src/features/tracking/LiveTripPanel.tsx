import { useEffect, useMemo, useState } from "react";
import { APIProvider } from "@vis.gl/react-google-maps";
import { collection, onSnapshot, query, where } from "firebase/firestore";
import { db } from "../../services/firebase/firebase";
import { TripMap, type MapStop } from "./TripMap";
import { useActiveTrips, useLiveTrip, type ActiveTrip } from "./useLiveTrip";
import { etaMinutes, type GeoPoint } from "./trackingPolicy";
import "./tracking.css";

type StopDoc = { id: string; name: string; latitude: number; longitude: number; sequence: number };

/** Staff view: active trips in the school, the selected bus on the map, freshness and ETA to a chosen stop. */
export function LiveTripPanel({ schoolId }: { schoolId: string }) {
  const { trips, error } = useActiveTrips(schoolId);
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const trip = trips?.find((t) => t.tripId === selectedId) ?? trips?.[0] ?? null;

  return (
    <APIProvider apiKey={import.meta.env.VITE_GOOGLE_MAPS_API_KEY}>
      <div className="akt-panel">
        <aside className="akt-trips" aria-label="Active trips">
          <h2>Buses on the road</h2>
          {error && <p className="akt-note">Couldn't load trips: {error}</p>}
          {trips?.length === 0 && <p className="akt-note">No trips are running. Trips appear here when a driver taps Start trip.</p>}
          <ul>
            {trips?.map((t) => (
              <li key={t.tripId}>
                <button aria-pressed={t.tripId === trip?.tripId} onClick={() => setSelectedId(t.tripId)}>
                  Vehicle {t.vehicleId}
                  <span>Route {t.routeId}</span>
                </button>
              </li>
            ))}
          </ul>
        </aside>
        {trip ? <TripView key={trip.tripId} trip={trip} /> : <div className="akt-empty" />}
      </div>
    </APIProvider>
  );
}

function TripView({ trip }: { trip: ActiveTrip }) {
  const live = useLiveTrip(trip);
  const stops = useRouteStops(trip);
  const [follow, setFollow] = useState(true);
  const [targetId, setTargetId] = useState<string | null>(null);

  const mapStops: MapStop[] = stops.map((s) => ({
    id: s.id, name: s.name, point: { latitude: s.latitude, longitude: s.longitude }, highlighted: s.id === targetId,
  }));
  const routePath: GeoPoint[] = useMemo(() => stops.map((s) => ({ latitude: s.latitude, longitude: s.longitude })), [stops]);
  const target = mapStops.find((s) => s.highlighted);

  return (
    <section className="akt-view">
      <TripMap
        model={{
          vehicle: live.kind === "live" ? live.location.point : null,
          headingDeg: live.kind === "live" ? live.location.headingDeg : null,
          freshness: live.kind === "live" ? live.freshness : null,
          stops: mapStops,
          routePath,
          followVehicle: follow,
        }}
        onUserGesture={() => setFollow(false)}
        onStopClick={setTargetId}
      />
      {!follow && live.kind === "live" && (
        <button className="akt-center" onClick={() => setFollow(true)}>Center on bus</button>
      )}
      <StatusBar live={live} target={target} />
    </section>
  );
}

function StatusBar({ live, target }: { live: ReturnType<typeof useLiveTrip>; target?: MapStop }) {
  if (live.kind === "waiting") {
    return <div className="akt-status" data-state="waiting"><strong>Trip started</strong> Waiting for the bus location…</div>;
  }
  const label = {
    LIVE: "Live",
    DELAYED: `Updated ${live.ageSeconds}s ago`,
    STALE: "Location not updating",
    OFFLINE: "Driver's phone is offline",
  }[live.freshness];
  const eta = target ? etaMinutes(live.location, target.point, live.freshness) : null;
  return (
    <div className="akt-status" data-state={live.freshness.toLowerCase()} role="status">
      <strong>{label}</strong>
      {live.location.speedKmh != null && <span>{Math.round(live.location.speedKmh)} km/h</span>}
      <span>
        {target
          ? eta != null ? `About ${eta} min to ${target.name}` : "Arrival time unavailable"
          : "Select a stop to see arrival time"}
      </span>
    </div>
  );
}

function useRouteStops(trip: ActiveTrip) {
  const [stops, setStops] = useState<StopDoc[]>([]);
  useEffect(() => {
    const q = query(collection(db, "stops"), where("schoolId", "==", trip.schoolId), where("routeId", "==", trip.routeId));
    return onSnapshot(q, (snap) =>
      setStops(snap.docs.map((d) => ({ id: d.id, ...(d.data() as Omit<StopDoc, "id">) })).sort((a, b) => a.sequence - b.sequence)),
    );
  }, [trip.schoolId, trip.routeId]);
  return stops;
}
