import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { api, CATEGORIES, label, PRIORITIES, time } from "../api.js";

export default function IncidentPage({ engineer }) {
  const { id } = useParams();
  const [detail, setDetail] = useState(null);
  const [choice, setChoice] = useState({ category: "", priority: "" });
  const [resolution, setResolution] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    let timer;
    let active = true;
    async function load(triesLeft) {
      try {
        const next = await api(`/incidents/${id}`);
        if (!active) return;
        setDetail(next);
        if (next.suggestion) {
          // Fill in the suggestion, but keep anything the engineer already picked.
          setChoice((c) => ({ category: c.category || next.suggestion.category, priority: c.priority || next.suggestion.priority }));
        } else if (engineer && next.incident.status === "NEW" && triesLeft > 0) {
          timer = setTimeout(() => load(triesLeft - 1), 2000);
        }
      } catch (e) {
        if (active) setError(e.message);
      }
    }
    setDetail(null);
    setChoice({ category: "", priority: "" });
    load(30);
    return () => { active = false; clearTimeout(timer); };
  }, [id, engineer]);

  async function send(event, action, body) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      setDetail(await api(`/incidents/${id}/${action}`, { method: "POST", body }));
    } catch (e) {
      setError(e.message);
    }
    setBusy(false);
  }

  if (!detail) return error ? <p className="error" role="alert">{error}</p> : <p className="muted">Loading…</p>;

  const { incident, suggestion, similar } = detail;
  const pick = (e) => setChoice({ ...choice, [e.target.name]: e.target.value });
  const changed = suggestion && (incident.category ?? choice.category) + (incident.priority ?? choice.priority) !== suggestion.category + suggestion.priority;
  return (
    <>
      <div className="row">
        <h1>#{incident.id} {incident.title}</h1>
        <span className={`badge ${incident.status}`}>{label(incident.status)}</span>
      </div>
      {error && <p className="error" role="alert">{error}</p>}
      <div className={engineer ? "columns" : undefined}>
        <div>
          <section className="card">
            <h2>Report</h2>
            <p className="text">{detail.description}</p>
            <dl>
              <dt>Reported</dt><dd>{time(incident.createdAt)} by {incident.reporterName}</dd>
              {incident.category && <><dt>Category</dt><dd>{label(incident.category)}</dd></>}
              {incident.priority && <><dt>Priority</dt><dd>{incident.priority}</dd></>}
              {detail.engineerName && <><dt>Engineer</dt><dd>{detail.engineerName}</dd></>}
              {incident.dueAt && incident.status !== "RESOLVED" && <><dt>Fix by</dt><dd>{time(incident.dueAt)}{incident.overdue && <strong className="error"> Overdue</strong>}</dd></>}
              {detail.resolvedAt && <><dt>Resolved</dt><dd>{time(detail.resolvedAt)}</dd></>}
              {detail.resolution && <><dt>Fix</dt><dd>{detail.resolution}</dd></>}
            </dl>
          </section>
          {engineer && incident.status === "NEW" && (
            <form className="card" onSubmit={(e) => send(e, "triage", choice)}>
              <h2>Your decision</h2>
              <label>Category
                <select name="category" required value={choice.category} onChange={pick}>
                  <option value="">Choose…</option>
                  {CATEGORIES.map((c) => <option key={c} value={c}>{label(c)}</option>)}
                </select>
              </label>
              <label>Priority
                <select name="priority" required value={choice.priority} onChange={pick}>
                  <option value="">Choose…</option>
                  {Object.entries(PRIORITIES).map(([p, text]) => <option key={p} value={p}>{text}</option>)}
                </select>
              </label>
              <button disabled={busy}>{suggestion && !changed ? "Accept and start work" : "Start work"}</button>
            </form>
          )}
          {engineer && incident.status === "IN_PROGRESS" && (
            <form className="card" onSubmit={(e) => send(e, "resolve", { resolution })}>
              <h2>Resolve</h2>
              <label>What fixed it?
                <textarea required maxLength={2000} rows={3} value={resolution} onChange={(e) => setResolution(e.target.value)} />
              </label>
              <button disabled={busy}>Mark as resolved</button>
            </form>
          )}
        </div>
        {engineer && (
          <div>
            <section className="card" aria-live="polite">
              <h2>{suggestion?.source === "RULES" ? "Suggestion (keyword rules)" : "AI suggestion"}</h2>
              {suggestion ? (
                <>
                  <p><strong>{label(suggestion.category)}, {suggestion.priority}</strong></p>
                  <p>{suggestion.reason}</p>
                  <h3>First steps</h3>
                  <ol>{suggestion.steps.map((s) => <li key={s}>{s}</li>)}</ol>
                  {changed && incident.category && <p className="muted">The engineer changed this suggestion.</p>}
                </>
              ) : <p className="muted">{incident.status === "NEW" ? "Working on it…" : "None was ready in time."}</p>}
            </section>
            <section className="card">
              <h2>Similar past incidents</h2>
              {similar.length === 0 && <p className="muted">None found.</p>}
              {similar.map((s) => (
                <article key={s.id}>
                  <Link to={`/incidents/${s.id}`}>#{s.id} {s.title}</Link> <span className="muted">{s.matchPercent}% match</span>
                  <p>Fix: {s.resolution}</p>
                </article>
              ))}
            </section>
          </div>
        )}
      </div>
    </>
  );
}
