import { useEffect, useState } from "react";
import { api, label } from "../api.js";

export default function DashboardPage() {
  const [data, setData] = useState(null);
  const [error, setError] = useState("");

  useEffect(() => {
    api("/dashboard").then(setData).catch((e) => setError(e.message));
  }, []);

  if (!data) return error ? <p className="error" role="alert">{error}</p> : <p className="muted">Loading…</p>;

  const tiles = [
    ["Open", data.open],
    ["Overdue", data.overdue],
    ["Resolved", data.resolved],
    ["Average time to fix", data.averageFixHours === null ? "–" : `${data.averageFixHours} h`],
    ["Suggestions accepted", data.acceptedPercent === null ? "–" : `${data.acceptedPercent}%`],
  ];
  const rows = Object.entries(data.openByCategory).sort((a, b) => b[1] - a[1]);
  const largest = Math.max(1, ...rows.map(([, count]) => count));
  return (
    <>
      <h1>Dashboard</h1>
      <dl className="tiles">
        {tiles.map(([name, value]) => <div className="card" key={name}><dt>{name}</dt><dd>{value}</dd></div>)}
      </dl>
      <section className="card">
        <h2>Open incidents by category</h2>
        {rows.length === 0 && <p className="muted">Nothing is open.</p>}
        <table className="bars">
          <tbody>
            {rows.map(([category, count]) => (
              <tr key={category}>
                <th scope="row">{label(category)}</th>
                <td className="num">{count}</td>
                <td className="track"><div className="bar" style={{ width: `${(100 * count) / largest}%` }} /></td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </>
  );
}
