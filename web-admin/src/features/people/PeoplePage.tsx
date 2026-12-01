import { useState, type FormEvent } from "react";
import { collection, query, where } from "firebase/firestore";
import { callable, db } from "../../services/firebase/firebase";
import { isSchoolAdmin, useAuth } from "../../auth/AuthContext";
import { errorText, useLiveQuery } from "../../hooks/useQuery";
import type { AppUser } from "../../types";

export type CreateUserReq = { email: string; name: string; phone?: string; role: string; schoolId: string; licenseNumber?: string };
export const createSchoolUser = callable<CreateUserReq, { uid: string; setupLink: string }>("createSchoolUser");

const roleNames: Record<string, string> = {
  SCHOOL_ADMIN: "School admin", TRANSPORT_MANAGER: "Transport manager", DRIVER: "Driver", PARENT: "Parent", SCHOOL_STAFF: "Staff",
};

export function PeoplePage() {
  const { session } = useAuth();
  const schoolId = session!.schoolId!;
  const users = useLiveQuery<AppUser>(query(collection(db, "users"), where("schoolId", "==", schoolId)), `users-${schoolId}`);
  const [filter, setFilter] = useState("ALL");

  return (
    <section className="akt-page">
      <h1>People</h1>
      {isSchoolAdmin(session!.role) && (
        <CreateUserForm schoolId={schoolId} roles={["PARENT", "DRIVER", "TRANSPORT_MANAGER", "SCHOOL_STAFF"]} />
      )}
      <label className="akt-inline">Show
        <select value={filter} onChange={(e) => setFilter(e.target.value)}>
          <option value="ALL">Everyone</option>
          {Object.entries(roleNames).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
        </select>
      </label>
      {users.error && <p className="akt-error">{users.error}</p>}
      <div className="akt-table-wrap">
        <table className="akt-table">
          <thead><tr><th>Name</th><th>Email</th><th>Phone</th><th>Role</th></tr></thead>
          <tbody>
            {users.rows?.filter((u) => filter === "ALL" || u.role === filter).sort((a, b) => a.name.localeCompare(b.name)).map((u) => (
              <tr key={u.id}><td>{u.name}</td><td>{u.email}</td><td>{u.phone}</td><td>{roleNames[u.role] ?? u.role}</td></tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}

/** Creates the account; the person sets their own password from the one-time link. */
export function CreateUserForm({ schoolId, roles }: { schoolId: string; roles: string[] }) {
  const [form, setForm] = useState({ name: "", email: "", phone: "", role: roles[0], licenseNumber: "" });
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState<{ email: string; link: string } | null>(null);
  const [error, setError] = useState<string | null>(null);
  const set = (k: keyof typeof form) => (e: { target: { value: string } }) => setForm({ ...form, [k]: e.target.value });

  async function submit(e: FormEvent) {
    e.preventDefault(); setBusy(true); setError(null); setResult(null);
    try {
      const r = await createSchoolUser({ ...form, schoolId });
      setResult({ email: form.email, link: r.setupLink });
      setForm({ name: "", email: "", phone: "", role: form.role, licenseNumber: "" });
    } catch (err) { setError(errorText(err)); }
    finally { setBusy(false); }
  }

  return (
    <>
      <form className="akt-form" onSubmit={submit}>
        <label>Name<input value={form.name} onChange={set("name")} required /></label>
        <label>Email<input type="email" value={form.email} onChange={set("email")} required /></label>
        <label>Phone<input value={form.phone} onChange={set("phone")} /></label>
        <label>Role
          <select value={form.role} onChange={set("role")}>
            {roles.map((r) => <option key={r} value={r}>{roleNames[r]}</option>)}
          </select>
        </label>
        {form.role === "DRIVER" && <label>Licence no.<input value={form.licenseNumber} onChange={set("licenseNumber")} /></label>}
        <button className="akt-primary" disabled={busy}>{busy ? "Creating…" : "Create account"}</button>
      </form>
      {error && <p className="akt-error" role="alert">{error}</p>}
      {result && (
        <div className="akt-callout" role="status">
          <p>Account created for {result.email}. Send them this link to set a password. It works once.</p>
          <div className="akt-copy">
            <input readOnly value={result.link} aria-label="Password setup link" onFocus={(e) => e.target.select()} />
            <button type="button" onClick={() => navigator.clipboard.writeText(result.link)}>Copy link</button>
          </div>
        </div>
      )}
    </>
  );
}
