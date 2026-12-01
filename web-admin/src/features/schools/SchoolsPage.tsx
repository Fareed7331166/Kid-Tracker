import { useState, type FormEvent } from "react";
import { collection, query } from "firebase/firestore";
import { callable, db } from "../../services/firebase/firebase";
import { errorText, useLiveQuery } from "../../hooks/useQuery";
import { CreateUserForm } from "../people/PeoplePage";
import type { School } from "../../types";

const createSchool = callable<{ name: string; address: string; contactNumber: string }, { schoolId: string }>("createSchool");

export function SchoolsPage() {
  const schools = useLiveQuery<School>(query(collection(db, "schools")), "schools");
  const [f, setF] = useState({ name: "", address: "", contactNumber: "" });
  const [error, setError] = useState<string | null>(null);
  const [open, setOpen] = useState<string | null>(null);

  async function submit(e: FormEvent) {
    e.preventDefault(); setError(null);
    try { const r = await createSchool(f); setF({ name: "", address: "", contactNumber: "" }); setOpen(r.schoolId); }
    catch (err) { setError(errorText(err)); }
  }

  return (
    <section className="akt-page">
      <h1>Schools</h1>
      <form className="akt-form" onSubmit={submit}>
        <label>School name<input value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} required /></label>
        <label>Address<input value={f.address} onChange={(e) => setF({ ...f, address: e.target.value })} /></label>
        <label>Phone<input value={f.contactNumber} onChange={(e) => setF({ ...f, contactNumber: e.target.value })} /></label>
        <button className="akt-primary">Add school</button>
      </form>
      {error && <p className="akt-error" role="alert">{error}</p>}
      <ul className="akt-list">
        {schools.rows?.map((s) => (
          <li key={s.id}>
            <button className="akt-row-btn" aria-expanded={open === s.id} onClick={() => setOpen(open === s.id ? null : s.id)}>
              <strong>{s.name}</strong><span>{s.status === "ACTIVE" ? "Active" : s.status} · {s.subscriptionPlan}</span>
            </button>
            {open === s.id && (
              <div className="akt-sub">
                <p className="akt-note">Create the school's first admin. They add everyone else.</p>
                <CreateUserForm schoolId={s.id} roles={["SCHOOL_ADMIN"]} />
              </div>
            )}
          </li>
        ))}
      </ul>
    </section>
  );
}
