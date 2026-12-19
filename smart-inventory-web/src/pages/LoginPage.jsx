import { useState } from "react";
import { Navigate, useNavigate } from "react-router-dom";
import { api, getToken, saveSession } from "../api";

export default function LoginPage() {
  const navigate = useNavigate();
  const [username, setUsername] = useState("ADMIN");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  if (getToken()) {
    return <Navigate to="/" replace />;
  }

  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      const data = await api("/api/auth/login", {
        method: "POST",
        body: { username, password },
      });
      saveSession(data.token, data.username);
      navigate("/");
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="login-shell">
      <section className="login-hero">
        <div>
          <div className="brand-kicker">Computer Science & Engineering</div>
          <h1>Smart Inventory</h1>
          <p>
            A warehouse ledger for purchase stock, official transfers, and returns.
            Built from the original desktop system, now on the web.
          </p>
        </div>
        <div className="hero-meta">
          <span>BAY 04 / DOCK A</span>
          <span>LEDGER MODE</span>
          <span>SINGLE OPERATOR</span>
        </div>
      </section>
      <section className="login-panel">
        <form className="login-card" onSubmit={submit}>
          <div className="brand-kicker">Sign in</div>
          <h2>Open the ledger</h2>
          {error && <div className="flash error">{error}</div>}
          <label>
            Username
            <input value={username} onChange={(e) => setUsername(e.target.value)} autoFocus />
          </label>
          <div style={{ height: 12 }} />
          <label>
            Password
            <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} />
          </label>
          <div style={{ height: 20 }} />
          <button className="btn copper" type="submit" disabled={busy}>
            {busy ? "Checking…" : "Enter"}
          </button>
        </form>
      </section>
    </div>
  );
}
