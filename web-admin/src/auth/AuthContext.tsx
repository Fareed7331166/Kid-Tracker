import { createContext, useContext, useEffect, useState, type ReactNode } from "react";
import { onIdTokenChanged, signOut as fbSignOut, type User } from "firebase/auth";
import { auth } from "../services/firebase/firebase";

export type Role = "SUPER_ADMIN" | "SCHOOL_ADMIN" | "TRANSPORT_MANAGER" | "DRIVER" | "PARENT" | "SCHOOL_STAFF";
const ROLES: Role[] = ["SUPER_ADMIN", "SCHOOL_ADMIN", "TRANSPORT_MANAGER", "DRIVER", "PARENT", "SCHOOL_STAFF"];

export type Session = { user: User; role: Role | null; schoolId: string | null };
type AuthValue = { loading: boolean; session: Session | null; refreshClaims: () => Promise<void>; signOut: () => Promise<void> };

const Ctx = createContext<AuthValue | null>(null);

/** Role and tenant come from ID-token custom claims (set by Cloud Functions), never from Firestore. */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [loading, setLoading] = useState(true);
  const [session, setSession] = useState<Session | null>(null);

  useEffect(
    () =>
      onIdTokenChanged(auth, async (user) => {
        if (!user) { setSession(null); setLoading(false); return; }
        const { claims } = await user.getIdTokenResult();
        const role = ROLES.includes(claims.role as Role) ? (claims.role as Role) : null;
        setSession({ user, role, schoolId: typeof claims.schoolId === "string" ? claims.schoolId : null });
        setLoading(false);
      }),
    [],
  );

  const value: AuthValue = {
    loading,
    session,
    refreshClaims: async () => { await auth.currentUser?.getIdToken(true); },
    signOut: () => fbSignOut(auth),
  };
  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}

export function useAuth() {
  const v = useContext(Ctx);
  if (!v) throw new Error("useAuth outside AuthProvider");
  return v;
}

export const canManage = (r: Role | null) => r === "SCHOOL_ADMIN" || r === "TRANSPORT_MANAGER";
export const isSchoolAdmin = (r: Role | null) => r === "SCHOOL_ADMIN";
