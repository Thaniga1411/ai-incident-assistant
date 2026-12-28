import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { api } from "../api.js";

export default function ReportPage() {
  const navigate = useNavigate();
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      const incident = await api("/incidents", { method: "POST", body: Object.fromEntries(new FormData(event.target)) });
      navigate(`/incidents/${incident.id}`);
    } catch (e) {
      setError(e.message);
      setBusy(false);
    }
  }

  return (
    <>
      <h1>Report a problem</h1>
      <form className="card" onSubmit={submit}>
        <label>What is wrong?<input name="title" required maxLength={150} placeholder="Calls are not reaching the sales queue" /></label>
        <label>
          Details
          <textarea name="description" required maxLength={3000} rows={6}
            placeholder="When did it start? Who is affected? What did you see?" />
        </label>
        <p className="muted">Don't include passwords or customer details.</p>
        {error && <p className="error" role="alert">{error}</p>}
        <button disabled={busy}>Send report</button>
      </form>
    </>
  );
}
