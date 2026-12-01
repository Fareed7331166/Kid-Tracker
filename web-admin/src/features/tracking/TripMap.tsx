import { useEffect, useRef } from "react";
import { AdvancedMarker, Map, Pin, useMap } from "@vis.gl/react-google-maps";
import { FOLLOW_ZOOM, isFaded, type Freshness, type GeoPoint } from "./trackingPolicy";

export type MapStop = { id: string; name: string; point: GeoPoint; highlighted: boolean };

/** Mirrors shared TripMapModel; rendered with the same 5 rules as Android and iOS. */
export type TripMapModel = {
  vehicle: GeoPoint | null;
  headingDeg: number | null;
  freshness: Freshness | null;
  stops: MapStop[];
  routePath: GeoPoint[];
  followVehicle: boolean;
};

const toLatLng = (p: GeoPoint) => ({ lat: p.latitude, lng: p.longitude });
const LAHORE = { lat: 31.5204, lng: 74.3587 }; // initial view only, before any vehicle is known

export function TripMap(props: {
  model: TripMapModel;
  onUserGesture: () => void;
  onStopClick?: (stopId: string) => void;
}) {
  const { model, onUserGesture, onStopClick } = props;
  const programmatic = useRef(false);

  return (
    <Map
      className="akt-map"
      mapId={import.meta.env.VITE_GOOGLE_MAP_ID || "DEMO_MAP_ID"}
      defaultCenter={LAHORE}
      defaultZoom={12}
      disableDefaultUI
      zoomControl
      gestureHandling="greedy"
      onDragstart={() => onUserGesture()}
      onZoomChanged={() => { if (!programmatic.current) onUserGesture(); }}
      onIdle={() => { programmatic.current = false; }}
    >
      <FollowCamera vehicle={model.vehicle} follow={model.followVehicle} programmatic={programmatic} />
      <RouteLine path={model.routePath} />

      {model.stops.map((s) => (
        <AdvancedMarker key={s.id} position={toLatLng(s.point)} title={s.name} onClick={() => onStopClick?.(s.id)}>
          <Pin
            background={s.highlighted ? "#F4B323" : "#1769AA"}
            borderColor={s.highlighted ? "#8A6210" : "#0E4570"}
            glyphColor="#FFFFFF"
          />
        </AdvancedMarker>
      ))}

      {model.vehicle && (
        <AdvancedMarker position={toLatLng(model.vehicle)} title="School bus" zIndex={10}>
          <BusGlyph headingDeg={model.headingDeg ?? 0} faded={isFaded(model.freshness)} />
        </AdvancedMarker>
      )}
    </Map>
  );
}

/** Same glyph as Android/iOS: white ring, yellow disc, blue arrow rotated to heading. */
function BusGlyph({ headingDeg, faded }: { headingDeg: number; faded: boolean }) {
  return (
    <svg
      width="32" height="32" viewBox="0 0 32 32" aria-hidden
      style={{ transform: `translateY(50%) rotate(${headingDeg}deg)`, opacity: faded ? 0.45 : 1, transition: "transform 0.6s linear" }}
    >
      <circle cx="16" cy="16" r="16" fill="#FFFFFF" />
      <circle cx="16" cy="16" r="13.4" fill="#F4B323" />
      <path d="M16 5.6 L23.2 24 L16 19.5 L8.8 24 Z" fill="#1769AA" />
    </svg>
  );
}

function FollowCamera(props: { vehicle: GeoPoint | null; follow: boolean; programmatic: { current: boolean } }) {
  const map = useMap();
  const { vehicle, follow, programmatic } = props;
  useEffect(() => {
    if (!map || !vehicle || !follow) return;
    programmatic.current = true;
    if (map.getZoom() !== FOLLOW_ZOOM) map.setZoom(FOLLOW_ZOOM);
    map.panTo(toLatLng(vehicle));
  }, [map, vehicle?.latitude, vehicle?.longitude, follow]);
  return null;
}

function RouteLine({ path }: { path: GeoPoint[] }) {
  const map = useMap();
  useEffect(() => {
    if (!map || path.length < 2) return;
    const line = new google.maps.Polyline({
      path: path.map(toLatLng), strokeColor: "#1769AA", strokeOpacity: 0.85, strokeWeight: 5, map,
    });
    return () => line.setMap(null);
  }, [map, path]);
  return null;
}
