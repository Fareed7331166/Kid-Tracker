import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { AuthProvider, useAuth, type Role } from "../auth/AuthContext";
import { LoginPage } from "../auth/LoginPage";
import { SchoolLayout, SuperLayout } from "../layouts/SchoolLayout";
import { LiveTripPanel } from "../features/tracking/LiveTripPanel";
import { StudentsPage } from "../features/students/StudentsPage";
import { PeoplePage } from "../features/people/PeoplePage";
import { FleetPage } from "../features/fleet/FleetPage";
import { GuardianLinksPage } from "../features/links/GuardianLinksPage";
import { SchoolsPage } from "../features/schools/SchoolsPage";

const SCHOOL_PORTAL: Role[] = ["SCHOOL_ADMIN", "TRANSPORT_MANAGER", "SCHOOL_STAFF"];

export function App() {
  return (
    <AuthProvider>
      <BrowserRouter><Gate /></BrowserRouter>
    </AuthProvider>
  );
}

/** Routes by role claim. Hiding a page is UX only — Firestore rules and Functions enforce access. */
function Gate() {
  const { loading, session, refreshClaims, signOut } = useAuth();
  if (loading) return <p className="akt-center-msg">Loading…</p>;
  if (!session) return <LoginPage />;

  const { role, schoolId } = session;
  if (role === "SUPER_ADMIN") {
    return (
      <Routes>
        <Route element={<SuperLayout />}>
          <Route path="/schools" element={<SchoolsPage />} />
          <Route path="*" element={<Navigate to="/schools" replace />} />
        </Route>
      </Routes>
    );
  }
  if (role && SCHOOL_PORTAL.includes(role) && schoolId) {
    return (
      <Routes>
        <Route element={<SchoolLayout />}>
          <Route path="/live" element={<div className="akt-live"><LiveTripPanel schoolId={schoolId} /></div>} />
          <Route path="/students" element={<StudentsPage />} />
          <Route path="/people" element={<PeoplePage />} />
          <Route path="/fleet" element={<FleetPage />} />
          <Route path="/links" element={<GuardianLinksPage />} />
          <Route path="*" element={<Navigate to="/live" replace />} />
        </Route>
      </Routes>
    );
  }
  const mobileRole = role === "DRIVER" || role === "PARENT";
  return (
    <main className="akt-center-msg">
      <h1>{mobileRole ? "Use the Aura Kid Track app" : "Your account isn't set up yet"}</h1>
      <p>{mobileRole
        ? "Driver and parent accounts work in the mobile app on Android and iPhone."
        : "The school hasn't given this account a role. Once they do, check again."}</p>
      {!mobileRole && <button className="akt-primary" onClick={refreshClaims}>Check again</button>}
      <button className="akt-link" onClick={signOut}>Sign out</button>
    </main>
  );
}
