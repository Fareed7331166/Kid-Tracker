import { useEffect, useState } from "react";
import { onSnapshot, type Query } from "firebase/firestore";

export type Row<T> = T & { id: string };

/** Live Firestore query. Pass null to skip. `key` must change when the query changes. */
export function useLiveQuery<T>(q: Query | null, key: string) {
  const [rows, setRows] = useState<Row<T>[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    if (!q) { setRows([]); return; }
    setRows(null); setError(null);
    return onSnapshot(
      q,
      (snap) => setRows(snap.docs.map((d) => ({ id: d.id, ...(d.data() as T) }))),
      (e) => setError(e.code === "permission-denied" ? "You don't have access to this list." : e.message),
    );
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key]);
  return { rows, error };
}

export function errorText(e: unknown): string {
  if (e && typeof e === "object" && "message" in e) return String((e as { message: unknown }).message);
  return "Something went wrong.";
}
