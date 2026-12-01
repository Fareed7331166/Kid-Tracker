// Line-for-line port of shared/.../domain/tracking/TrackingPolicy.kt.
// Same constants, same cases in trackingPolicy.test.ts. Change both together.

export type GeoPoint = { latitude: number; longitude: number };
export type Freshness = "LIVE" | "DELAYED" | "STALE" | "OFFLINE";

export type LiveLocation = {
  driverId: string;
  tripId: string;
  point: GeoPoint;
  speedKmh: number | null;
  headingDeg: number | null;
  updatedAtMillis: number; // server time
  isOnline: boolean;
};

export const LIVE_MAX_AGE_MS = 30_000;
export const DELAYED_MAX_AGE_MS = 120_000;
export const ETA_MIN_SPEED_KMH = 15;
export const ETA_ROAD_FACTOR = 1.3;
export const FOLLOW_ZOOM = 15;

export function freshness(loc: LiveLocation, serverNowMillis: number): Freshness {
  if (!loc.isOnline) return "OFFLINE";
  const age = Math.max(0, serverNowMillis - loc.updatedAtMillis);
  if (age <= LIVE_MAX_AGE_MS) return "LIVE";
  if (age <= DELAYED_MAX_AGE_MS) return "DELAYED";
  return "STALE";
}

export const isFaded = (f: Freshness | null) => f === "STALE" || f === "OFFLINE";

export function etaMinutes(loc: LiveLocation, target: GeoPoint, f: Freshness): number | null {
  if (f === "STALE" || f === "OFFLINE") return null;
  const km = distanceKm(loc.point, target) * ETA_ROAD_FACTOR;
  const speed = Math.max(loc.speedKmh ?? 0, ETA_MIN_SPEED_KMH);
  return Math.max(1, Math.ceil((km / speed) * 60));
}

export function distanceKm(a: GeoPoint, b: GeoPoint): number {
  const r = 6371;
  const rad = (d: number) => (d * Math.PI) / 180;
  const dLat = rad(b.latitude - a.latitude);
  const dLng = rad(b.longitude - a.longitude);
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(rad(a.latitude)) * Math.cos(rad(b.latitude)) * Math.sin(dLng / 2) ** 2;
  return 2 * r * Math.atan2(Math.sqrt(h), Math.sqrt(1 - h));
}
