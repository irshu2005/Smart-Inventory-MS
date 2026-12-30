import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { api } from "../api";

export default function DashboardPage() {
  const [data, setData] = useState(null);
  const [error, setError] = useState("");

  useEffect(() => {
    api("/api/dashboard")
      .then(setData)
      .catch((err) => setError(err.message));
  }, []);

  return (
    <div>
      <div className="page-head">
        <div>
          <div className="page-kicker">Welcome</div>
          <h1 className="page-title">Operations floor</h1>
          <p className="muted">If this is a first run, enter initial records before item entry.</p>
        </div>
      </div>
      {error && <div className="flash error">{error}</div>}
      <div className="stat-grid">
        <Stat label="Active items" value={data?.activeItems} />
        <Stat label="Categories" value={data?.categories} />
        <Stat label="Vendors" value={data?.vendors} />
        <Stat label="Open transfers" value={data?.openTransfers} />
      </div>
      <div className="split">
        <div className="panel">
          <h3>Start a movement</h3>
          <p className="muted">Search stock, then transfer to a branch office. Returnable goods come back through the return dock.</p>
          <div className="actions" style={{ marginTop: 16 }}>
            <Link className="btn copper" to="/stock">Stock query</Link>
            <Link className="btn" to="/transfers">Transfer</Link>
            <Link className="btn ghost" to="/returns">Return</Link>
          </div>
        </div>
        <div className="panel">
          <h3>Operator desk</h3>
          <p className="muted">Signed in as</p>
          <strong>{data?.username || "—"}</strong>
          <p className="muted" style={{ marginTop: 12 }}>
            Account, password, and session controls are in the profile menu at the top right.
          </p>
          <p className="muted">Branch offices on file: {data?.branchOffices ?? "—"}</p>
        </div>
      </div>
    </div>
  );
}

function Stat({ label, value }) {
  return (
    <div className="stat-card">
      <span>{label}</span>
      <strong>{value ?? "—"}</strong>
    </div>
  );
}
