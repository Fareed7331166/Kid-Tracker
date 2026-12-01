// Run from firebase/tests:  npm install  &&  npm run test:emulator
import { readFileSync } from "node:fs";
import { afterAll, beforeAll, beforeEach, describe, it } from "vitest";
import {
  assertFails, assertSucceeds, initializeTestEnvironment, RulesTestEnvironment,
} from "@firebase/rules-unit-testing";
import { doc, getDoc, setDoc, updateDoc } from "firebase/firestore";
import { ref, get, set, serverTimestamp } from "firebase/database";

let env: RulesTestEnvironment;
const A = "schoolA", B = "schoolB";

const as = (uid: string, role: string, schoolId?: string) =>
  env.authenticatedContext(uid, schoolId ? { role, schoolId } : { role });

beforeAll(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-aura-kid-track",
    firestore: { rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8"), host: "127.0.0.1", port: 8080 },
    database: { rules: readFileSync(new URL("../database.rules.json", import.meta.url), "utf8"), host: "127.0.0.1", port: 9000 },
  });
});
afterAll(async () => { await env.cleanup(); });

beforeEach(async () => {
  await env.clearFirestore();
  await env.clearDatabase();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const fs = ctx.firestore();
    await setDoc(doc(fs, "schools/schoolA"), { name: "A" });
    await setDoc(doc(fs, "schools/schoolB"), { name: "B" });
    await setDoc(doc(fs, "students/s1"), { schoolId: A, name: "Ali", routeId: "r1", status: "ACTIVE" });
    await setDoc(doc(fs, "students/s2"), { schoolId: A, name: "Sara", routeId: "r2", status: "ACTIVE" });
    await setDoc(doc(fs, "guardianLinks/s1_parent1"), { schoolId: A, studentId: "s1", parentId: "parent1", authorizationStatus: "APPROVED" });
    await setDoc(doc(fs, "guardianLinks/s2_parent1"), { schoolId: A, studentId: "s2", parentId: "parent1", authorizationStatus: "PENDING" });
    await setDoc(doc(fs, "drivers/driver1"), { schoolId: A, assignedVehicleId: "v1", assignedRouteId: "r1", status: "ACTIVE" });
    await setDoc(doc(fs, "users/parent1"), { schoolId: A, role: "PARENT", name: "P", phone: "" });
    const db = ctx.database();
    await set(ref(db, "activeTrips/schoolA/v1"), { tripId: "t1", driverId: "driver1", viewers: { parent1: true } });
  });
});

describe("Firestore tenant + guardian rules", () => {
  it("unauthenticated users read nothing", async () => {
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), "students/s1")));
  });
  it("parent reads an APPROVED linked child", async () => {
    await assertSucceeds(getDoc(doc(as("parent1", "PARENT", A).firestore(), "students/s1")));
  });
  it("parent cannot read a PENDING linked child", async () => {
    await assertFails(getDoc(doc(as("parent1", "PARENT", A).firestore(), "students/s2")));
  });
  it("parent cannot create their own guardian link", async () => {
    await assertFails(setDoc(doc(as("parent1", "PARENT", A).firestore(), "guardianLinks/s2_parent1"),
      { schoolId: A, studentId: "s2", parentId: "parent1", authorizationStatus: "APPROVED" }));
  });
  it("admin of school B cannot read school A students", async () => {
    await assertFails(getDoc(doc(as("adminB", "SCHOOL_ADMIN", B).firestore(), "students/s1")));
  });
  it("admin of school A reads own students", async () => {
    await assertSucceeds(getDoc(doc(as("adminA", "SCHOOL_ADMIN", A).firestore(), "students/s1")));
  });
  it("admin cannot move a student to another tenant", async () => {
    await assertFails(updateDoc(doc(as("adminA", "SCHOOL_ADMIN", A).firestore(), "students/s1"), { schoolId: B }));
  });
  it("driver reads students on own route only", async () => {
    const fs = as("driver1", "DRIVER", A).firestore();
    await assertSucceeds(getDoc(doc(fs, "students/s1")));
    await assertFails(getDoc(doc(fs, "students/s2")));
  });
  it("user cannot escalate own role", async () => {
    await assertFails(updateDoc(doc(as("parent1", "PARENT", A).firestore(), "users/parent1"), { role: "SCHOOL_ADMIN" }));
    await assertSucceeds(updateDoc(doc(as("parent1", "PARENT", A).firestore(), "users/parent1"), { phone: "123" }));
  });
  it("transport manager cannot hand-edit driver assignments", async () => {
    await assertFails(updateDoc(doc(as("tm", "TRANSPORT_MANAGER", A).firestore(), "drivers/driver1"), { assignedRouteId: "r2" }));
  });
  it("clients cannot write trips or attendance", async () => {
    const fs = as("driver1", "DRIVER", A).firestore();
    await assertFails(setDoc(doc(fs, "trips/x"), { schoolId: A, driverId: "driver1", tripStatus: "ACTIVE" }));
    await assertFails(setDoc(doc(fs, "attendance/x"), { schoolId: A, studentId: "s1", recordedBy: "driver1" }));
  });
});

describe("Realtime Database live location rules", () => {
  const loc = (driverId = "driver1", tripId = "t1") => ({
    driverId, tripId, latitude: 31.5, longitude: 74.3, speed: 30, heading: 90,
    updatedAt: serverTimestamp(), isOnline: true,
  });

  it("assigned driver writes location for the active trip", async () => {
    await assertSucceeds(set(ref(as("driver1", "DRIVER", A).database(), "liveLocations/schoolA/v1"), loc()));
  });
  it("another driver cannot write that vehicle", async () => {
    await assertFails(set(ref(as("driver2", "DRIVER", A).database(), "liveLocations/schoolA/v1"), loc("driver2")));
  });
  it("driver cannot write with a wrong tripId or a client clock", async () => {
    const db = as("driver1", "DRIVER", A).database();
    await assertFails(set(ref(db, "liveLocations/schoolA/v1"), loc("driver1", "other")));
    await assertFails(set(ref(db, "liveLocations/schoolA/v1"), { ...loc(), updatedAt: 1 }));
  });
  it("no writes once the trip gate is closed", async () => {
    await env.withSecurityRulesDisabled(async (ctx) => { await set(ref(ctx.database(), "activeTrips/schoolA/v1"), null); });
    await assertFails(set(ref(as("driver1", "DRIVER", A).database(), "liveLocations/schoolA/v1"), loc()));
  });
  it("parent cannot write location", async () => {
    await assertFails(set(ref(as("parent1", "PARENT", A).database(), "liveLocations/schoolA/v1"), loc("parent1")));
  });
  it("approved viewer parent can read; others cannot", async () => {
    await assertSucceeds(get(ref(as("parent1", "PARENT", A).database(), "liveLocations/schoolA/v1")));
    await assertFails(get(ref(as("parent9", "PARENT", A).database(), "liveLocations/schoolA/v1")));
    await assertFails(get(ref(as("parent1", "PARENT", B).database(), "liveLocations/schoolA/v1")));
  });
});
