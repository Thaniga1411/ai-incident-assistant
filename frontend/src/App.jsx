import { useEffect, useState } from "react";
import { Link, Navigate, Route, Routes, useNavigate } from "react-router-dom";
import { loadSession, saveSession } from "./api.js";
import AuthPage from "./pages/AuthPage.jsx";
import DashboardPage from "./pages/DashboardPage.jsx";
import IncidentPage from "./pages/IncidentPage.jsx";
import ListPage from "./pages/ListPage.jsx";
import ReportPage from "./pages/ReportPage.jsx";

export default function App() {
  const [session, setSession] = useState(loadSession);
  const navigate = useNavigate();

  function update(next) {
    saveSession(next);
    setSession(next);
  }

  // Go home, so the next person to sign in does not land on this user's page.
  function signOut() {
    update(null);
    navigate("/");
  }

  useEffect(() => {
    const expire = () => update(null);
    window.addEventListener("session-expired", expire);
    return () => window.removeEventListener("session-expired", expire);
  }, []);

  if (!session) return <AuthPage onSignIn={update} />;

  const engineer = session.role === "ENGINEER";
  return (
    <>
      <header>
        <Link className="brand" to="/">Incident Assistant</Link>
        <nav>
          <Link to="/">{engineer ? "Incidents" : "My incidents"}</Link>
          {engineer ? <Link to="/dashboard">Dashboard</Link> : <Link to="/new">Report</Link>}
          <span className="muted">{session.fullName}</span>
          <button className="plain" onClick={signOut}>Sign out</button>
        </nav>
      </header>
      <main>
        <Routes>
          <Route path="/" element={<ListPage engineer={engineer} />} />
          {engineer && <Route path="/dashboard" element={<DashboardPage />} />}
          {!engineer && <Route path="/new" element={<ReportPage />} />}
          <Route path="/incidents/:id" element={<IncidentPage engineer={engineer} />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
    </>
  );
}
