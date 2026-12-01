// One-time: give an existing Auth user the SUPER_ADMIN claim. Nobody can do this from an app.
// Real project: set GOOGLE_APPLICATION_CREDENTIALS to a service-account key kept OUTSIDE the repo.
//   node bootstrap-super-admin.mjs you@example.com aura-kid-track-dev
import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore, FieldValue } from "firebase-admin/firestore";

const [email, projectId] = process.argv.slice(2);
if (!email || !projectId) { console.error("Usage: node bootstrap-super-admin.mjs <email> <projectId>"); process.exit(1); }

initializeApp({ projectId });
const user = await getAuth().getUserByEmail(email);
await getAuth().setCustomUserClaims(user.uid, { role: "SUPER_ADMIN" });
await getFirestore().doc(`users/${user.uid}`).set(
  { email, name: user.displayName ?? email, role: "SUPER_ADMIN", schoolId: null, status: "ACTIVE", createdAt: FieldValue.serverTimestamp() },
  { merge: true },
);
console.log(`✔ ${email} is SUPER_ADMIN. Sign out and back in to pick up the role.`);
