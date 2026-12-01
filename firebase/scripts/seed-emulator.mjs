// Fills the LOCAL emulators with one school and one account per role so every role can be tried end to end.
// Refuses to run against a real project.
//   firebase emulators:start   (in another terminal, from firebase/)
//   node seed-emulator.mjs                      (demo-aura-kid-track)
//   $env:PROJECT_ID='aura-kid-track-dev'; node seed-emulator.mjs   (PowerShell, same ID as the apps)
import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore, FieldValue } from "firebase-admin/firestore";

process.env.FIREBASE_AUTH_EMULATOR_HOST ??= "127.0.0.1:9099";
process.env.FIRESTORE_EMULATOR_HOST ??= "127.0.0.1:8080";
// Must match the project ID the emulators were started with and the apps use.
const projectId = process.env.PROJECT_ID || "demo-aura-kid-track";
if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) throw new Error("Emulator seeding only.");
console.log(`Seeding emulators for project "${projectId}"…`);

initializeApp({ projectId });
const auth = getAuth();
const db = getFirestore();
const PASSWORD = "Test1234!";
const schoolId = "demo-school";

async function user(email, name, claims) {
  let u;
  try { u = await auth.getUserByEmail(email); } catch { u = await auth.createUser({ email, password: PASSWORD, displayName: name }); }
  await auth.setCustomUserClaims(u.uid, claims);
  await db.doc(`users/${u.uid}`).set({ name, email, phone: "", role: claims.role, schoolId: claims.schoolId ?? null, status: "ACTIVE", createdAt: FieldValue.serverTimestamp() });
  return u.uid;
}

await db.doc(`schools/${schoolId}`).set({ name: "Demo Grammar School", address: "Lahore", contactNumber: "", status: "ACTIVE", subscriptionPlan: "TRIAL", createdAt: FieldValue.serverTimestamp() });

const superUid = await user("super@aura.test", "Platform Admin", { role: "SUPER_ADMIN" });
const adminUid = await user("admin@aura.test", "School Admin", { role: "SCHOOL_ADMIN", schoolId });
const tmUid = await user("transport@aura.test", "Transport Manager", { role: "TRANSPORT_MANAGER", schoolId });
const staffUid = await user("staff@aura.test", "Front Office", { role: "SCHOOL_STAFF", schoolId });
const driverUid = await user("driver@aura.test", "Imran (Driver)", { role: "DRIVER", schoolId });
const parentUid = await user("parent@aura.test", "Ayesha (Parent)", { role: "PARENT", schoolId });
const otherParentUid = await user("parent2@aura.test", "Unlinked Parent", { role: "PARENT", schoolId });

// Illustrative coordinates for local testing only.
const routeId = "route-1", vehicleId = "bus-1";
await db.doc(`routes/${routeId}`).set({ schoolId, routeName: "Morning Route A", status: "ACTIVE" });
const stops = [
  ["stop-1", "Stop 1", 31.4697, 74.2728, 1],
  ["stop-2", "Stop 2", 31.4812, 74.3051, 2],
  ["stop-3", "School gate", 31.5204, 74.3587, 3],
];
for (const [id, name, latitude, longitude, sequence] of stops) {
  await db.doc(`stops/${id}`).set({ schoolId, routeId, name, latitude, longitude, sequence });
}
await db.doc(`vehicles/${vehicleId}`).set({ schoolId, registrationNumber: "LEA-1234", capacity: 30, driverId: driverUid, status: "ACTIVE" });
await db.doc(`drivers/${driverUid}`).set({ schoolId, userId: driverUid, name: "Imran (Driver)", licenseNumber: "", assignedVehicleId: vehicleId, assignedRouteId: routeId, status: "ACTIVE" });

await db.doc("students/student-1").set({
  schoolId, name: "Ali Khan", className: "Grade 3", section: "B", status: "ACTIVE",
  routeId, stopId: "stop-1", stopName: "Stop 1", stopLatitude: 31.4697, stopLongitude: 74.2728,
});
await db.doc("students/student-2").set({
  schoolId, name: "Sara Ahmed", className: "Grade 5", section: "A", status: "ACTIVE",
  routeId, stopId: "stop-2", stopName: "Stop 2", stopLatitude: 31.4812, stopLongitude: 74.3051,
});
await db.doc(`guardianLinks/student-1_${parentUid}`).set({
  schoolId, studentId: "student-1", parentId: parentUid, relationship: "Mother",
  authorizationStatus: "APPROVED", approvedBy: adminUid, approvedAt: FieldValue.serverTimestamp(),
});

console.log(`Seeded. Password for every account: ${PASSWORD}
  super@aura.test      SUPER_ADMIN        (web)
  admin@aura.test      SCHOOL_ADMIN       (web)
  transport@aura.test  TRANSPORT_MANAGER  (web)
  staff@aura.test      SCHOOL_STAFF       (web, read-only)
  driver@aura.test     DRIVER             (mobile) — assigned bus LEA-1234, Morning Route A
  parent@aura.test     PARENT             (mobile) — linked to Ali Khan
  parent2@aura.test    PARENT             (mobile) — no child linked, should see nothing`);
void superUid; void tmUid; void staffUid; void otherParentUid;
