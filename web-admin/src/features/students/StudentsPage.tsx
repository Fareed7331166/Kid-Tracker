import { useState, type FormEvent } from "react";
import { addDoc, collection, doc, query, updateDoc, where } from "firebase/firestore";
import { db } from "../../services/firebase/firebase";
import { canManage, isSchoolAdmin, useAuth } from "../../auth/AuthContext";
import { errorText, useLiveQuery } from "../../hooks/useQuery";
import type { Route, Stop, Student } from "../../types";

export function StudentsPage() {
  const { session } = useAuth();
  const schoolId = session!.schoolId!;
  const role = session!.role;
  const students = useLiveQuery<Student>(query(collection(db, "students"), where("schoolId", "==", schoolId)), `students-${schoolId}`);
  const routes = useLiveQuery<Route>(query(collection(db, "routes"), where("schoolId", "==", schoolId)), `routes-${schoolId}`);
  const stops = useLiveQuery<Stop>(query(collection(db, "stops"), where("schoolId", "==", schoolId)), `stops-${schoolId}`);
  const [error, setError] = useState<string | null>(null);

  async function setRouteStop(id: string, routeId: string, stopId: string) {
    const stop = stops.rows?.find((s) => s.id === stopId);
    try {
      await updateDoc(doc(db, "students", id), {
        routeId: routeId || null,
        stopId: stop?.id ?? null,
        // Denormalised so parents see their child's stop without reading the route's other stops.
        stopName: stop?.name ?? null, stopLatitude: stop?.latitude ?? null, stopLongitude: stop?.longitude ?? null,
      });
    } catch (e) { setError(errorText(e)); }
  }

  return (
    <section className="akt-page">
      <h1>Students</h1>
      {isSchoolAdmin(role) && <AddStudent schoolId={schoolId} onError={setError} />}
      {error && <p className="akt-error" role="alert">{error}</p>}
      {students.error && <p className="akt-error">{students.error}</p>}
      <div className="akt-table-wrap">
        <table className="akt-table">
          <thead><tr><th>Name</th><th>Class</th><th>Route</th><th>Stop</th></tr></thead>
          <tbody>
            {students.rows?.sort((a, b) => a.name.localeCompare(b.name)).map((s) => (
              <tr key={s.id}>
                <td>{s.name}</td>
                <td>{[s.className, s.section].filter(Boolean).join(" ")}</td>
                <td>
                  <select disabled={!canManage(role)} value={s.routeId ?? ""} onChange={(e) => setRouteStop(s.id, e.target.value, "")} aria-label={`Route for ${s.name}`}>
                    <option value="">No route</option>
                    {routes.rows?.map((r) => <option key={r.id} value={r.id}>{r.routeName}</option>)}
                  </select>
                </td>
                <td>
                  <select disabled={!canManage(role) || !s.routeId} value={s.stopId ?? ""} onChange={(e) => setRouteStop(s.id, s.routeId ?? "", e.target.value)} aria-label={`Stop for ${s.name}`}>
                    <option value="">Choose stop</option>
                    {stops.rows?.filter((st) => st.routeId === s.routeId).sort((a, b) => a.sequence - b.sequence)
                      .map((st) => <option key={st.id} value={st.id}>{st.name}</option>)}
                  </select>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
        {students.rows?.length === 0 && <p className="akt-note">No students yet. Add the first one above.</p>}
      </div>
    </section>
  );
}

function AddStudent({ schoolId, onError }: { schoolId: string; onError: (e: string | null) => void }) {
  const [name, setName] = useState("");
  const [className, setClassName] = useState("");
  const [section, setSection] = useState("");
  async function submit(e: FormEvent) {
    e.preventDefault(); onError(null);
    try {
      await addDoc(collection(db, "students"), { schoolId, name: name.trim(), className: className.trim(), section: section.trim(), status: "ACTIVE", routeId: null, stopId: null });
      setName(""); setClassName(""); setSection("");
    } catch (err) { onError(errorText(err)); }
  }
  return (
    <form className="akt-form" onSubmit={submit}>
      <label>Name<input value={name} onChange={(e) => setName(e.target.value)} required /></label>
      <label>Class<input value={className} onChange={(e) => setClassName(e.target.value)} /></label>
      <label>Section<input value={section} onChange={(e) => setSection(e.target.value)} /></label>
      <button className="akt-primary">Add student</button>
    </form>
  );
}
