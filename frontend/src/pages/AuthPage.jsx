import { useEffect, useState } from "react";
import { api } from "../api.js";

export default function AuthPage({ onSignIn }) {
  const [creating, setCreating] = useState(false);
  const [demo, setDemo] = useState(false);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    api("/auth/options").then((o) => setDemo(o.demo)).catch(() => {});
  }, []);

  async function enter(path, body) {
    setBusy(true);
    setError("");
    try {
      onSignIn(await api(`/auth/${path}`, { method: "POST", body }));
    } catch (e) {
      setError(e.message);
      setBusy(false);
    }
  }

  function submit(event) {
    event.preventDefault();
    enter(creating ? "register" : "login", Object.fromEntries(new FormData(event.target)));
  }

  return (
    <main className="narrow">
      <h1>Incident Assistant</h1>
      <p className="muted">Report a problem. AI suggests a category, a priority and similar past fixes, and a support engineer decides.</p>
      {demo && (
        <section className="card">
          <h2>Try the demo</h2>
          <p>All incidents are made up. Other visitors can see what you type, so don't enter real details.</p>
          <div className="actions">
            <button disabled={busy} onClick={() => enter("demo", { role: "ENGINEER" })}>Enter as engineer</button>
            <button disabled={busy} onClick={() => enter("demo", { role: "REPORTER" })}>Enter as reporter</button>
          </div>
        </section>
      )}
      <form className="card" onSubmit={submit}>
        <h2>{creating ? "Create an account" : "Sign in"}</h2>
        {creating && <label>Full name<input name="fullName" required maxLength={100} autoComplete="name" /></label>}
        <label>Email<input name="email" type="email" required autoComplete="email" /></label>
        <label>
          Password
          <input name="password" type="password" required minLength={creating ? 8 : undefined}
            autoComplete={creating ? "new-password" : "current-password"} />
        </label>
        {error && <p className="error" role="alert">{error}</p>}
        <button disabled={busy}>{creating ? "Create account" : "Sign in"}</button>
        <button type="button" className="plain" onClick={() => { setCreating(!creating); setError(""); }}>
          {creating ? "I already have an account" : "Create an account"}
        </button>
      </form>
    </main>
  );
}
