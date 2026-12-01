import { useState, type FormEvent } from "react";
import { collection, query, where } from "firebase/firestore";
import { callable, db } from "../../services/firebase/firebase";
import { isSchoolAdmin, useAuth } from "../../auth/AuthContext";
import { errorText, useLiveQuery } from "../../hooks/useQuery";
import type { AppUser, GuardianLink, Student } from "../../types";

const setGuardianLink = callable<{ studentId: string; parentId: string; relationship?: string; status: "APPROVED" | "REVOKED" }, { ok: boolean }>("setGuardianLink");

export function GuardianLinksPage() {
  const { session } = useAuth();
  const schoolId = session!.schoolId!;
  const admin = isSchoolAdmin(session!.role);
  const links = useLiveQuery<GuardianLink>(query(collection(db, "guardianLinks"), where("schoolId", "==", schoolId)), `gl-${schoolId}`);
  const students = useLiveQuery<Student>(query(collection(db, "students"), where("schoolId", "==", schoolId)), `st-${schoolId}`);
  const parents = useLiveQuery<AppUser>(
    query(collection(db, "users"), where("schoolId", "==", schoolId), where("role", "==", "PARENT")), `pa-${schoolId}`,
  );
  const [f, setF] = useState({ studentId: "", parentId: "", relationship: "Mother" });
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const studentName = (id: string) => students.rows?.find((s) => s.id === id)?.name ?? id;
  const parent = (id: string) => parents.rows?.find((p) => p.id === id);

  async function run(req: Parameters<typeof setGuardianLink>[0]) {
    setError(null); setBusy(true);
    try { await setGuardianLink(req); } catch (e) { setError(errorText(e)); } finally { setBusy(false); }
  }

  return (
    <section className="akt-page">
      <h1>Parent links</h1>
      <p className="akt-note">A parent sees a child and their bus only after you approve the link here. Check guardian identity first.</p>
      {admin && (
        <form className="akt-form" onSubmit={(e: FormEvent) => { e.preventDefault(); run({ ...f, status: "APPROVED" }); }}>
          <label>Student<select value={f.studentId} onChange={(e) => setF({ ...f, studentId: e.target.value })} required>
            <option value="">Choose</option>{students.rows?.map((s) => <option key={s.id} value={s.id}>{s.name} ({s.className})</option>)}</select></label>
          <label>Parent<select value={f.parentId} onChange={(e) => setF({ ...f, parentId: e.target.value })} required>
            <option value="">Choose</option>{parents.rows?.map((p) => <option key={p.id} value={p.id}>{p.name} ({p.email})</option>)}</select></label>
          <label>Relationship<input value={f.relationship} onChange={(e) => setF({ ...f, relationship: e.target.value })} /></label>
          <button className="akt-primary" disabled={busy}>Approve link</button>
        </form>
      )}
      {error && <p className="akt-error" role="alert">{error}</p>}
      <div className="akt-table-wrap">
        <table className="akt-table">
          <thead><tr><th>Student</th><th>Parent</th><th>Relationship</th><th>Status</th>{admin && <th />}</tr></thead>
          <tbody>
            {links.rows?.map((l) => (
              <tr key={l.id}>
                <td>{studentName(l.studentId)}</td>
                <td>{parent(l.parentId)?.name ?? l.parentId}</td>
                <td>{l.relationship}</td>
                <td><span className={`akt-badge akt-${l.authorizationStatus.toLowerCase()}`}>{l.authorizationStatus === "APPROVED" ? "Approved" : l.authorizationStatus === "REVOKED" ? "Revoked" : "Pending"}</span></td>
                {admin && (
                  <td>
                    {l.authorizationStatus === "APPROVED"
                      ? <button className="akt-link" disabled={busy} onClick={() => run({ studentId: l.studentId, parentId: l.parentId, status: "REVOKED" })}>Revoke</button>
                      : <button className="akt-link" disabled={busy} onClick={() => run({ studentId: l.studentId, parentId: l.parentId, relationship: l.relationship, status: "APPROVED" })}>Approve</button>}
                  </td>
                )}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}
