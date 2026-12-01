import { useState, type FormEvent } from "react";
import { sendPasswordResetEmail, signInWithEmailAndPassword } from "firebase/auth";
import { FirebaseError } from "firebase/app";
import { auth } from "../services/firebase/firebase";

const messages: Record<string, string> = {
  "auth/invalid-credential": "Email or password is incorrect.",
  "auth/wrong-password": "Email or password is incorrect.",
  "auth/user-not-found": "Email or password is incorrect.",
  "auth/user-disabled": "This account is disabled. Contact the platform administrator.",
  "auth/too-many-requests": "Too many attempts. Wait a few minutes and try again.",
  "auth/network-request-failed": "Can't reach the server. Check your connection.",
  "auth/invalid-api-key": "The portal isn't connected to Firebase yet. Fill in .env.",
};
const toMessage = (e: unknown) =>
  e instanceof FirebaseError ? messages[e.code] ?? `Sign-in failed (${e.code}).` : "Sign-in failed.";

export function LoginPage() {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState<{ kind: "error" | "info"; text: string } | null>(null);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true); setMsg(null);
    try { await signInWithEmailAndPassword(auth, email.trim(), password); }
    catch (err) { setMsg({ kind: "error", text: toMessage(err) }); }
    finally { setBusy(false); }
  }

  async function reset() {
    if (!email.trim()) { setMsg({ kind: "error", text: "Enter your email first." }); return; }
    try {
      await sendPasswordResetEmail(auth, email.trim());
      setMsg({ kind: "info", text: `If an account exists for ${email.trim()}, a reset link is on its way.` });
    } catch (err) { setMsg({ kind: "error", text: toMessage(err) }); }
  }

  return (
    <main className="akt-login">
      <form onSubmit={submit} className="akt-login-card">
        <h1>Aura Kid Track</h1>
        <p className="akt-tagline">School portal</p>
        <label>Email<input type="email" autoComplete="username" value={email} onChange={(e) => setEmail(e.target.value)} required /></label>
        <label>Password<input type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} required /></label>
        {msg && <p className={msg.kind === "error" ? "akt-error" : "akt-info"} role="alert">{msg.text}</p>}
        <button className="akt-primary" disabled={busy}>{busy ? "Signing in…" : "Sign in"}</button>
        <button type="button" className="akt-link" onClick={reset}>Forgot password</button>
      </form>
    </main>
  );
}
