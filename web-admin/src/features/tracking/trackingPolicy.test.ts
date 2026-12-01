// Same cases as mobile/shared/src/commonTest/.../TrackingPolicyTest.kt (publish throttling is mobile-only).
import { describe, expect, it } from "vitest";
import { etaMinutes, freshness, type GeoPoint, type LiveLocation } from "./trackingPolicy";

const loc = (updatedAt: number, online = true, speed: number | null = 30): LiveLocation => ({
  driverId: "d1", tripId: "t1", point: { latitude: 31.5204, longitude: 74.3587 },
  speedKmh: speed, headingDeg: 90, updatedAtMillis: updatedAt, isOnline: online,
});

describe("freshness bands", () => {
  it("matches Kotlin", () => {
    expect(freshness(loc(100_000), 130_000)).toBe("LIVE");
    expect(freshness(loc(100_000), 130_001)).toBe("DELAYED");
    expect(freshness(loc(100_000), 220_000)).toBe("DELAYED");
    expect(freshness(loc(100_000), 220_001)).toBe("STALE");
    expect(freshness(loc(100_000, false), 100_000)).toBe("OFFLINE");
    expect(freshness(loc(100_000), 90_000)).toBe("LIVE");
  });
});

describe("eta", () => {
  const target: GeoPoint = { latitude: 31.5497, longitude: 74.3436 };
  it("matches Kotlin", () => {
    expect(etaMinutes(loc(0, true, 30), target, "LIVE")).toBe(10);
    expect(etaMinutes(loc(0, true, 0), target, "DELAYED")).toBe(19);
    expect(etaMinutes(loc(0), target, "STALE")).toBeNull();
    expect(etaMinutes(loc(0), { latitude: 31.5204, longitude: 74.3587 }, "LIVE")).toBe(1);
  });
});
