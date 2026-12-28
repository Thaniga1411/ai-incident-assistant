import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { api, label, time } from "../api.js";

export default function ListPage({ engineer }) {
  const [status, setStatus] = useState("");
  const [incidents, setIncidents] = useState(null);
  const [error, setError] = useState("");

  useEffect(() => {
    const request = new AbortController();
    setError("");
    api(`/incidents${status && `?status=${status}`}`, { signal: request.signal })
      .then(setIncidents)
      .catch((e) => e.name !== "AbortError" && setError(e.message));
    return () => request.abort();
  }, [status]);

  return (
    <>
      <div className="row">
        <h1>{engineer ? "Incidents" : "My incidents"}</h1>
        {engineer ? (
          <select aria-label="Status" value={status} onChange={(e) => setStatus(e.target.value)}>
            <option value="">All</option>
            {["NEW", "IN_PROGRESS", "RESOLVED"].map((s) => <option key={s} value={s}>{label(s)}</option>)}
          </select>
        ) : <Link className="button" to="/new">Report a problem</Link>}
      </div>
      {error && <p className="error" role="alert">{error}</p>}
      {incidents?.length === 0 && <p className="card muted">No incidents to show.</p>}
      {incidents?.length > 0 && (
        <div className="card scroll">
          <table>
            <thead><tr><th>Incident</th><th>Status</th><th>Priority</th><th>Reported</th><th>Fix by</th></tr></thead>
            <tbody>
              {incidents.map((i) => (
                <tr key={i.id}>
                  <td className="wrap"><Link to={`/incidents/${i.id}`}>#{i.id} {i.title}</Link></td>
                  <td><span className={`badge ${i.status}`}>{label(i.status)}</span></td>
                  <td>{i.priority ?? "–"}</td>
                  <td>{time(i.createdAt)}</td>
                  <td>{i.status === "RESOLVED" || !i.dueAt ? "–" : time(i.dueAt)}{i.overdue && <strong className="error"> Overdue</strong>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
