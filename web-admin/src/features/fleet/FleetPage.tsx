import { useState, type FormEvent } from "react";
import { addDoc, collection, deleteDoc, doc, query, where } from "firebase/firestore";
import { callable, db } from "../../services/firebase/firebase";
import { canManage, useAuth } from "../../auth/AuthContext";
import { errorText, useLiveQuery, type Row } from "../../hooks/useQuery";
import type { Driver, Route, Stop, Vehicle } from "../../types";

const assignDriver = callable<{ driverId: string; vehicleId: string; routeId: string }, { ok: boolean }>("assignDriver");

export function FleetPage() {
  const { session } = useAuth();
  const schoolId = session!.schoolId!;
  const editable = canManage(session!.role);
  const vehicles = useLiveQuery<Vehicle>(query(collection(db, "vehicles"), where("schoolId", "==", schoolId)), `v-${schoolId}`);
  const routes = useLiveQuery<Route>(query(collection(db, "routes"), where("schoolId", "==", schoolId)), `r-${schoolId}`);
  const drivers = useLiveQuery<Driver>(query(collection(db, "drivers"), where("schoolId", "==", schoolId)), `d-${schoolId}`);
  const [error, setError] = useState<string | null>(null);

  return (
    <section className="akt-page">
      <h1>Buses &amp; routes</h1>
      {error && <p className="akt-error" role="alert">{error}</p>}
      <div className="akt-grid">
        <Vehicles rows={vehicles.rows ?? []} drivers={drivers.rows ?? []} schoolId={schoolId} editable={editable} onError={setError} />
        <Routes rows={routes.rows ?? []} schoolId={schoolId} editable={editable} onError={setError} />
      </div>
      <Assignments drivers={drivers.rows ?? []} vehicles={vehicles.rows ?? []} routes={routes.rows ?? []} editable={editable} onError={setError} />
    </section>
  );
}

function Vehicles(p: { rows: Row<Vehicle>[]; drivers: Row<Driver>[]; schoolId: string; editable: boolean; onError: (e: string | null) => void }) {
  const [reg, setReg] = useState("");
  const [capacity, setCapacity] = useState("30");
  async function add(e: FormEvent) {
    e.preventDefault(); p.onError(null);
    try {
      await addDoc(collection(db, "vehicles"), { schoolId: p.schoolId, registrationNumber: reg.trim().toUpperCase(), capacity: Number(capacity) || 0, driverId: null, status: "ACTIVE" });
      setReg("");
    } catch (err) { p.onError(errorText(err)); }
  }
  return (
    <div className="akt-block">
      <h2>Buses</h2>
      {p.editable && (
        <form className="akt-form" onSubmit={add}>
          <label>Registration<input value={reg} onChange={(e) => setReg(e.target.value)} required /></label>
          <label>Seats<input type="number" min={1} value={capacity} onChange={(e) => setCapacity(e.target.value)} /></label>
          <button className="akt-primary">Add bus</button>
        </form>
      )}
      <ul className="akt-list">
        {p.rows.map((v) => (
          <li key={v.id}>
            <strong>{v.registrationNumber}</strong>
            <span>{v.capacity} seats · {p.drivers.find((d) => d.id === v.driverId)?.name ?? "No driver"}</span>
          </li>
        ))}
      </ul>
    </div>
  );
}

function Routes(p: { rows: Row<Route>[]; schoolId: string; editable: boolean; onError: (e: string | null) => void }) {
  const [name, setName] = useState("");
  const [open, setOpen] = useState<string | null>(null);
  async function add(e: FormEvent) {
    e.preventDefault(); p.onError(null);
    try { await addDoc(collection(db, "routes"), { schoolId: p.schoolId, routeName: name.trim(), status: "ACTIVE" }); setName(""); }
    catch (err) { p.onError(errorText(err)); }
  }
  return (
    <div className="akt-block">
      <h2>Routes</h2>
      {p.editable && (
        <form className="akt-form" onSubmit={add}>
          <label>Route name<input value={name} onChange={(e) => setName(e.target.value)} required /></label>
          <button className="akt-primary">Add route</button>
        </form>
      )}
      <ul className="akt-list">
        {p.rows.map((r) => (
          <li key={r.id}>
            <button className="akt-row-btn" aria-expanded={open === r.id} onClick={() => setOpen(open === r.id ? null : r.id)}>
              <strong>{r.routeName}</strong><span>{open === r.id ? "Hide stops" : "Stops"}</span>
            </button>
            {open === r.id && <Stops schoolId={p.schoolId} routeId={r.id} editable={p.editable} onError={p.onError} />}
          </li>
        ))}
      </ul>
    </div>
  );
}

function Stops(p: { schoolId: string; routeId: string; editable: boolean; onError: (e: string | null) => void }) {
  const stops = useLiveQuery<Stop>(
    query(collection(db, "stops"), where("schoolId", "==", p.schoolId), where("routeId", "==", p.routeId)),
    `s-${p.routeId}`,
  );
  const [f, setF] = useState({ name: "", lat: "", lng: "" });
  const sorted = [...(stops.rows ?? [])].sort((a, b) => a.sequence - b.sequence);
  async function add(e: FormEvent) {
    e.preventDefault(); p.onError(null);
    const lat = Number(f.lat), lng = Number(f.lng);
    if (!(lat >= -90 && lat <= 90 && lng >= -180 && lng <= 180)) { p.onError("Latitude must be -90..90 and longitude -180..180."); return; }
    try {
      await addDoc(collection(db, "stops"), {
        schoolId: p.schoolId, routeId: p.routeId, name: f.name.trim(), latitude: lat, longitude: lng,
        sequence: (sorted.at(-1)?.sequence ?? 0) + 1,
      });
      setF({ name: "", lat: "", lng: "" });
    } catch (err) { p.onError(errorText(err)); }
  }
  return (
    <div className="akt-sub">
      <ol>
        {sorted.map((s) => (
          <li key={s.id}>
            {s.name} <small>({s.latitude.toFixed(5)}, {s.longitude.toFixed(5)})</small>
            {p.editable && <button className="akt-link" onClick={() => deleteDoc(doc(db, "stops", s.id)).catch((e) => p.onError(errorText(e)))}>Remove</button>}
          </li>
        ))}
      </ol>
      {p.editable && (
        <form className="akt-form" onSubmit={add}>
          <label>Stop name<input value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} required /></label>
          <label>Latitude<input inputMode="decimal" value={f.lat} onChange={(e) => setF({ ...f, lat: e.target.value })} required /></label>
          <label>Longitude<input inputMode="decimal" value={f.lng} onChange={(e) => setF({ ...f, lng: e.target.value })} required /></label>
          <button className="akt-primary">Add stop</button>
        </form>
      )}
      <p className="akt-note">Tip: in Google Maps, long-press a spot to copy its coordinates.</p>
    </div>
  );
}

function Assignments(p: { drivers: Row<Driver>[]; vehicles: Row<Vehicle>[]; routes: Row<Route>[]; editable: boolean; onError: (e: string | null) => void }) {
  const [f, setF] = useState({ driverId: "", vehicleId: "", routeId: "" });
  const [busy, setBusy] = useState(false);
  async function submit(e: FormEvent) {
    e.preventDefault(); p.onError(null); setBusy(true);
    try { await assignDriver(f); setF({ driverId: "", vehicleId: "", routeId: "" }); }
    catch (err) { p.onError(errorText(err)); }
    finally { setBusy(false); }
  }
  const name = <T extends { id: string }>(rows: T[], id: string | null, key: keyof T) => (id ? (rows.find((r) => r.id === id)?.[key] as string) ?? id : "—");
  return (
    <div className="akt-block">
      <h2>Driver assignments</h2>
      {p.editable && (
        <form className="akt-form" onSubmit={submit}>
          <label>Driver<select value={f.driverId} onChange={(e) => setF({ ...f, driverId: e.target.value })} required>
            <option value="">Choose</option>{p.drivers.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}</select></label>
          <label>Bus<select value={f.vehicleId} onChange={(e) => setF({ ...f, vehicleId: e.target.value })} required>
            <option value="">Choose</option>{p.vehicles.map((v) => <option key={v.id} value={v.id}>{v.registrationNumber}</option>)}</select></label>
          <label>Route<select value={f.routeId} onChange={(e) => setF({ ...f, routeId: e.target.value })} required>
            <option value="">Choose</option>{p.routes.map((r) => <option key={r.id} value={r.id}>{r.routeName}</option>)}</select></label>
          <button className="akt-primary" disabled={busy}>Assign</button>
        </form>
      )}
      <div className="akt-table-wrap">
        <table className="akt-table">
          <thead><tr><th>Driver</th><th>Bus</th><th>Route</th></tr></thead>
          <tbody>{p.drivers.map((d) => (
            <tr key={d.id}><td>{d.name}</td><td>{name(p.vehicles, d.assignedVehicleId, "registrationNumber")}</td><td>{name(p.routes, d.assignedRouteId, "routeName")}</td></tr>
          ))}</tbody>
        </table>
        {p.drivers.length === 0 && <p className="akt-note">No drivers yet. Create driver accounts under People.</p>}
      </div>
    </div>
  );
}
