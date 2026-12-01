/**
 * Aura Kid Track — trusted server logic (Milestone 1).
 * Rules trust only custom claims {role, schoolId}; these Functions are the only writers
 * of roles, guardian approvals, trips and the RTDB activeTrips gate.
 */
import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore, FieldValue } from "firebase-admin/firestore";
import { getDatabase } from "firebase-admin/database";
import { onCall, HttpsError, CallableRequest } from "firebase-functions/v2/https";
import { setGlobalOptions } from "firebase-functions/v2";

initializeApp();
// Pick deliberately (data residency / latency) and keep consistent with Firestore/RTDB.
setGlobalOptions({ region: "asia-south1", maxInstances: 10 });

const db = getFirestore();
const rtdb = getDatabase();

const ROLES = ["SUPER_ADMIN", "SCHOOL_ADMIN", "TRANSPORT_MANAGER", "DRIVER", "PARENT", "SCHOOL_STAFF"] as const;
type Role = (typeof ROLES)[number];

interface Caller { uid: string; role: Role; schoolId?: string }

function caller(req: CallableRequest<unknown>): Caller {
  if (!req.auth) throw new HttpsError("unauthenticated", "Sign in required.");
  const role = req.auth.token.role as Role | undefined;
  if (!role || !ROLES.includes(role)) throw new HttpsError("permission-denied", "No role assigned.");
  return { uid: req.auth.uid, role, schoolId: req.auth.token.schoolId as string | undefined };
}

function requireString(v: unknown, name: string): string {
  if (typeof v !== "string" || v.trim() === "" || v.length > 128) {
    throw new HttpsError("invalid-argument", `${name} is required.`);
  }
  return v;
}

/** Assign a role + tenant to an existing Auth user. SUPER_ADMIN: any; SCHOOL_ADMIN: non-admin roles in own school. */
export const assignRole = onCall(async (req) => {
  const me = caller(req);
  const data = (req.data ?? {}) as Record<string, unknown>;
  const targetUid = requireString(data.uid, "uid");
  const role = requireString(data.role, "role") as Role;
  if (!ROLES.includes(role)) throw new HttpsError("invalid-argument", "Unknown role.");
  const schoolId = role === "SUPER_ADMIN" ? undefined : requireString(data.schoolId, "schoolId");

  if (me.role === "SCHOOL_ADMIN") {
    const allowed: Role[] = ["TRANSPORT_MANAGER", "DRIVER", "PARENT", "SCHOOL_STAFF"];
    if (!allowed.includes(role) || schoolId !== me.schoolId) {
      throw new HttpsError("permission-denied", "School admins can only assign non-admin roles in their school.");
    }
  } else if (me.role !== "SUPER_ADMIN") {
    throw new HttpsError("permission-denied", "Not allowed.");
  }
  if (schoolId && !(await db.doc(`schools/${schoolId}`).get()).exists) {
    throw new HttpsError("not-found", "School not found.");
  }

  const user = await getAuth().getUser(targetUid);
  await getAuth().setCustomUserClaims(targetUid, schoolId ? { role, schoolId } : { role });
  await db.doc(`users/${targetUid}`).set({
    email: user.email ?? "", role, schoolId: schoolId ?? null, status: "ACTIVE",
    roleAssignedBy: me.uid, roleAssignedAt: FieldValue.serverTimestamp(),
  }, { merge: true });
  // Client must call getIdToken(true) to pick up the new claims.
  return { ok: true };
});

/** School staff approve (or revoke) a parent ↔ student link. Link id is deterministic for rules. */
export const setGuardianLink = onCall(async (req) => {
  const me = caller(req);
  if (me.role !== "SCHOOL_ADMIN") throw new HttpsError("permission-denied", "School admin only.");
  const data = (req.data ?? {}) as Record<string, unknown>;
  const studentId = requireString(data.studentId, "studentId");
  const parentId = requireString(data.parentId, "parentId");
  const status = data.status === "REVOKED" ? "REVOKED" : "APPROVED";
  const relationship = typeof data.relationship === "string" ? data.relationship.slice(0, 40) : "GUARDIAN";

  const [student, parent] = await Promise.all([
    db.doc(`students/${studentId}`).get(),
    getAuth().getUser(parentId),
  ]);
  if (!student.exists || student.get("schoolId") !== me.schoolId) throw new HttpsError("not-found", "Student not found.");
  if (parent.customClaims?.role !== "PARENT" || parent.customClaims?.schoolId !== me.schoolId) {
    throw new HttpsError("failed-precondition", "Target user is not a parent of this school.");
  }

  await db.doc(`guardianLinks/${studentId}_${parentId}`).set({
    schoolId: me.schoolId, studentId, parentId, relationship,
    authorizationStatus: status, approvedBy: me.uid, approvedAt: FieldValue.serverTimestamp(),
  }, { merge: true });
  return { ok: true, status };
});

/** Driver starts a trip on their assigned vehicle/route. Opens the RTDB location gate. */
export const startTrip = onCall(async (req) => {
  const me = caller(req);
  if (me.role !== "DRIVER" || !me.schoolId) throw new HttpsError("permission-denied", "Drivers only.");
  const schoolId = me.schoolId;

  const tripRef = db.collection("trips").doc();
  const result = await db.runTransaction(async (tx) => {
    const driver = await tx.get(db.doc(`drivers/${me.uid}`));
    if (!driver.exists || driver.get("schoolId") !== schoolId || driver.get("status") !== "ACTIVE") {
      throw new HttpsError("failed-precondition", "No active driver record.");
    }
    const vehicleId = driver.get("assignedVehicleId") as string | undefined;
    const routeId = driver.get("assignedRouteId") as string | undefined;
    if (!vehicleId || !routeId) throw new HttpsError("failed-precondition", "Driver has no vehicle/route assignment.");

    const vehicle = await tx.get(db.doc(`vehicles/${vehicleId}`));
    if (!vehicle.exists || vehicle.get("schoolId") !== schoolId || vehicle.get("driverId") !== me.uid) {
      throw new HttpsError("failed-precondition", "Vehicle assignment mismatch.");
    }
    const open = await tx.get(db.collection("trips")
      .where("vehicleId", "==", vehicleId).where("tripStatus", "==", "ACTIVE").limit(1));
    if (!open.empty) throw new HttpsError("already-exists", "Vehicle already has an active trip.");

    // Parents allowed to view this trip = approved guardians of students on this route.
    const students = await tx.get(db.collection("students")
      .where("schoolId", "==", schoolId).where("routeId", "==", routeId).where("status", "==", "ACTIVE"));
    const parentIds = new Set<string>();
    for (const s of students.docs) {
      const links = await tx.get(db.collection("guardianLinks")
        .where("studentId", "==", s.id).where("authorizationStatus", "==", "APPROVED"));
      links.docs.forEach((l) => parentIds.add(l.get("parentId")));
    }

    tx.create(tripRef, {
      schoolId, vehicleId, routeId, driverId: me.uid, tripStatus: "ACTIVE",
      audienceParentIds: [...parentIds], startTime: FieldValue.serverTimestamp(),
      endTime: null, createdAt: FieldValue.serverTimestamp(),
    });
    return { vehicleId, routeId, parentIds: [...parentIds] };
  });

  const viewers: Record<string, true> = {};
  result.parentIds.forEach((p) => (viewers[p] = true));
  await rtdb.ref(`activeTrips/${schoolId}/${result.vehicleId}`).set({
    tripId: tripRef.id, driverId: me.uid, viewers, startedAt: Date.now(),
  });
  // Shape matches StartTripResult in the shared Kotlin data layer.
  return { tripId: tripRef.id, schoolId, vehicleId: result.vehicleId, routeId: result.routeId, driverId: me.uid };
});

/** Driver (or transport staff) ends the trip. Closes the gate and clears live position. */
export const endTrip = onCall(async (req) => {
  const me = caller(req);
  const tripId = requireString((req.data as Record<string, unknown> | undefined)?.tripId, "tripId");
  const tripRef = db.doc(`trips/${tripId}`);

  const trip = await db.runTransaction(async (tx) => {
    const t = await tx.get(tripRef);
    if (!t.exists || t.get("schoolId") !== me.schoolId) throw new HttpsError("not-found", "Trip not found.");
    const isOwnDriver = me.role === "DRIVER" && t.get("driverId") === me.uid;
    const isStaff = me.role === "SCHOOL_ADMIN" || me.role === "TRANSPORT_MANAGER";
    if (!isOwnDriver && !isStaff) throw new HttpsError("permission-denied", "Not allowed.");
    if (t.get("tripStatus") !== "ACTIVE") return t.data()!; // idempotent
    tx.update(tripRef, { tripStatus: "COMPLETED", endTime: FieldValue.serverTimestamp(), endedBy: me.uid });
    return t.data()!;
  });

  const base = `${trip.schoolId}/${trip.vehicleId}`;
  await rtdb.ref().update({ [`activeTrips/${base}`]: null, [`liveLocations/${base}`]: null });
  return { ok: true };
});

// ---------------------------------------------------------------------------
// Account & fleet administration
// ---------------------------------------------------------------------------

const SCHOOL_ROLES: Role[] = ["SCHOOL_ADMIN", "TRANSPORT_MANAGER", "DRIVER", "PARENT", "SCHOOL_STAFF"];
const ADMIN_CREATABLE: Role[] = ["TRANSPORT_MANAGER", "DRIVER", "PARENT", "SCHOOL_STAFF"];

function optionalString(v: unknown, max = 120): string {
  return typeof v === "string" ? v.trim().slice(0, max) : "";
}

/** Super admin creates a school (tenant). */
export const createSchool = onCall(async (req) => {
  const me = caller(req);
  if (me.role !== "SUPER_ADMIN") throw new HttpsError("permission-denied", "Super admin only.");
  const data = (req.data ?? {}) as Record<string, unknown>;
  const ref = db.collection("schools").doc();
  await ref.set({
    name: requireString(data.name, "name"),
    address: optionalString(data.address, 300),
    contactNumber: optionalString(data.contactNumber, 30),
    status: "ACTIVE",
    subscriptionPlan: optionalString(data.subscriptionPlan, 40) || "TRIAL",
    createdAt: FieldValue.serverTimestamp(),
    createdBy: me.uid,
  });
  return { schoolId: ref.id };
});

/**
 * Creates a Firebase Auth account with role claims and its profile docs.
 * No password is set: the result contains a one-time password-setup link to hand to the person.
 * SUPER_ADMIN: any school role in any school. SCHOOL_ADMIN: non-admin roles in own school.
 */
export const createSchoolUser = onCall(async (req) => {
  const me = caller(req);
  const data = (req.data ?? {}) as Record<string, unknown>;
  const email = requireString(data.email, "email").toLowerCase();
  if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email)) throw new HttpsError("invalid-argument", "Email is not valid.");
  const name = requireString(data.name, "name");
  const phone = optionalString(data.phone, 30);
  const role = requireString(data.role, "role") as Role;
  const schoolId = requireString(data.schoolId, "schoolId");

  if (me.role === "SUPER_ADMIN") {
    if (!SCHOOL_ROLES.includes(role)) throw new HttpsError("invalid-argument", "Unknown school role.");
  } else if (me.role === "SCHOOL_ADMIN") {
    if (!ADMIN_CREATABLE.includes(role) || schoolId !== me.schoolId) {
      throw new HttpsError("permission-denied", "School admins can add transport managers, drivers, parents and staff in their school.");
    }
  } else {
    throw new HttpsError("permission-denied", "Not allowed.");
  }
  const school = await db.doc(`schools/${schoolId}`).get();
  if (!school.exists || school.get("status") !== "ACTIVE") throw new HttpsError("failed-precondition", "School is not active.");

  let uid: string;
  try {
    uid = (await getAuth().createUser({ email, displayName: name, emailVerified: false, disabled: false })).uid;
  } catch (e) {
    if ((e as { code?: string }).code === "auth/email-already-exists") {
      throw new HttpsError("already-exists", "An account with this email already exists.");
    }
    throw e;
  }

  await getAuth().setCustomUserClaims(uid, { role, schoolId });
  const batch = db.batch();
  batch.set(db.doc(`users/${uid}`), {
    name, email, phone, role, schoolId, status: "ACTIVE",
    createdBy: me.uid, createdAt: FieldValue.serverTimestamp(),
  });
  if (role === "DRIVER") {
    batch.set(db.doc(`drivers/${uid}`), {
      schoolId, userId: uid, name, licenseNumber: optionalString(data.licenseNumber, 40),
      assignedVehicleId: null, assignedRouteId: null, status: "ACTIVE",
    });
  }
  await batch.commit();

  const setupLink = await getAuth().generatePasswordResetLink(email);
  return { uid, setupLink };
});

/** Admin / transport manager assigns a driver to a vehicle and route (keeps both sides consistent). */
export const assignDriver = onCall(async (req) => {
  const me = caller(req);
  if (me.role !== "SCHOOL_ADMIN" && me.role !== "TRANSPORT_MANAGER") throw new HttpsError("permission-denied", "Not allowed.");
  const data = (req.data ?? {}) as Record<string, unknown>;
  const driverId = requireString(data.driverId, "driverId");
  const vehicleId = requireString(data.vehicleId, "vehicleId");
  const routeId = requireString(data.routeId, "routeId");

  await db.runTransaction(async (tx) => {
    const [driver, vehicle, route] = await Promise.all([
      tx.get(db.doc(`drivers/${driverId}`)), tx.get(db.doc(`vehicles/${vehicleId}`)), tx.get(db.doc(`routes/${routeId}`)),
    ]);
    for (const d of [driver, vehicle, route]) {
      if (!d.exists || d.get("schoolId") !== me.schoolId) throw new HttpsError("not-found", "Driver, vehicle or route not found.");
    }
    const active = await tx.get(db.collection("trips").where("driverId", "==", driverId).where("tripStatus", "==", "ACTIVE").limit(1));
    if (!active.empty) throw new HttpsError("failed-precondition", "Driver is on an active trip. End it first.");

    const oldVehicleId = driver.get("assignedVehicleId") as string | null;
    const oldDriverId = vehicle.get("driverId") as string | null;
    const oldDriver = oldDriverId && oldDriverId !== driverId ? await tx.get(db.doc(`drivers/${oldDriverId}`)) : null;

    if (oldVehicleId && oldVehicleId !== vehicleId) tx.update(db.doc(`vehicles/${oldVehicleId}`), { driverId: null });
    if (oldDriver?.exists) tx.update(oldDriver.ref, { assignedVehicleId: null, assignedRouteId: null });
    tx.update(vehicle.ref, { driverId });
    tx.update(driver.ref, { assignedVehicleId: vehicleId, assignedRouteId: routeId });
  });
  return { ok: true };
});

/**
 * Driver records a pickup or drop-off. Doc id = {tripId}_{studentId}_{eventType}, so retries and
 * double taps write once. Notifies approved guardians in-app (FCM fan-out comes later).
 */
export const recordAttendance = onCall(async (req) => {
  const me = caller(req);
  if (me.role !== "DRIVER") throw new HttpsError("permission-denied", "Drivers only.");
  const data = (req.data ?? {}) as Record<string, unknown>;
  const tripId = requireString(data.tripId, "tripId");
  const studentId = requireString(data.studentId, "studentId");
  const eventType = data.eventType === "DROPPED_OFF" ? "DROPPED_OFF" : data.eventType === "PICKED_UP" ? "PICKED_UP" : null;
  if (!eventType) throw new HttpsError("invalid-argument", "eventType must be PICKED_UP or DROPPED_OFF.");

  const attendanceId = `${tripId}_${studentId}_${eventType}`;
  const created = await db.runTransaction(async (tx) => {
    const [trip, student, existing] = await Promise.all([
      tx.get(db.doc(`trips/${tripId}`)), tx.get(db.doc(`students/${studentId}`)), tx.get(db.doc(`attendance/${attendanceId}`)),
    ]);
    if (!trip.exists || trip.get("driverId") !== me.uid || trip.get("tripStatus") !== "ACTIVE") {
      throw new HttpsError("failed-precondition", "No active trip for this driver.");
    }
    if (!student.exists || student.get("schoolId") !== me.schoolId || student.get("routeId") !== trip.get("routeId")) {
      throw new HttpsError("failed-precondition", "Student is not on this trip's route.");
    }
    if (existing.exists) return null; // idempotent
    if (eventType === "DROPPED_OFF") {
      const picked = await tx.get(db.doc(`attendance/${tripId}_${studentId}_PICKED_UP`));
      if (!picked.exists) throw new HttpsError("failed-precondition", "Mark the student as picked up first.");
    }
    const links = await tx.get(db.collection("guardianLinks")
      .where("studentId", "==", studentId).where("authorizationStatus", "==", "APPROVED"));

    tx.create(db.doc(`attendance/${attendanceId}`), {
      schoolId: me.schoolId, studentId, tripId, eventType,
      eventTime: FieldValue.serverTimestamp(), recordedBy: me.uid, idempotencyKey: attendanceId,
    });
    const name = student.get("name") as string;
    const verb = eventType === "PICKED_UP" ? "was picked up" : "was dropped off";
    links.docs.forEach((l) => {
      tx.create(db.collection("notificationEvents").doc(), {
        schoolId: me.schoolId, userId: l.get("parentId"), type: eventType,
        title: `${name} ${verb}`, body: `${name} ${verb} by the school bus.`,
        studentId, tripId, createdAt: FieldValue.serverTimestamp(), readAt: null,
      });
    });
    return attendanceId;
  });
  return { attendanceId, created: created !== null };
});
