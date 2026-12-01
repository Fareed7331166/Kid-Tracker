import { NavLink, Outlet } from "react-router-dom";
import { doc, onSnapshot } from "firebase/firestore";
import { useEffect, useState } from "react";
import { db } from "../services/firebase/firebase";
import { useAuth } from "../auth/AuthContext";

const roleLabel: Record<string, string> = {
  SCHOOL_ADMIN: "School admin", TRANSPORT_MANAGER: "Transport manager", SCHOOL_STAFF: "Staff", SUPER_ADMIN: "Platform admin",
};

export function SchoolLayout() {
  const { session, signOut } = useAuth();
  const [schoolName, setSchoolName] = useState("");
  useEffect(() => {
    if (!session?.schoolId) return;
    return onSnapshot(doc(db, "schools", session.schoolId), (s) => setSchoolName((s.get("name") as string) ?? ""));
  }, [session?.schoolId]);

  return (
    <div className="akt-shell">
      <header className="akt-top">
        <strong>Aura Kid Track</strong>
        <span className="akt-school">{schoolName}</span>
        <span className="akt-who">{session?.user.email} · {roleLabel[session?.role ?? ""] ?? ""}</span>
        <button className="akt-link" onClick={signOut}>Sign out</button>
      </header>
      <nav className="akt-nav" aria-label="Sections">
        <NavLink to="/live">Live buses</NavLink>
        <NavLink to="/students">Students</NavLink>
        <NavLink to="/people">People</NavLink>
        <NavLink to="/fleet">Buses &amp; routes</NavLink>
        <NavLink to="/links">Parent links</NavLink>
      </nav>
      <main className="akt-main"><Outlet /></main>
    </div>
  );
}

export function SuperLayout() {
  const { session, signOut } = useAuth();
  return (
    <div className="akt-shell">
      <header className="akt-top">
        <strong>Aura Kid Track</strong>
        <span className="akt-school">Platform</span>
        <span className="akt-who">{session?.user.email} · Platform admin</span>
        <button className="akt-link" onClick={signOut}>Sign out</button>
      </header>
      <main className="akt-main"><Outlet /></main>
    </div>
  );
}
