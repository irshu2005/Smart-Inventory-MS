import { NavLink, Outlet } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";

const navClass = ({ isActive }: { isActive: boolean }) => (isActive ? "nav-link active" : "nav-link");

export function Layout() {
  const { user, logout } = useAuth();
  if (!user) return null;
  const isAdmin = user.role === "ADMIN";
  return (
    <div className="layout">
      <aside className="sidebar">
        <h1>Smart Inventory</h1>
        <div className="sub">Central Warehouse Ledger</div>
        <NavLink to="/" end className={navClass}>Dashboard</NavLink>
        <div className="nav-section">Inventory</div>
        <NavLink to="/stock-lots" className={navClass}>Stock Lots</NavLink>
        <NavLink to="/transfers" className={navClass}>Transfers</NavLink>
        <NavLink to="/returns" className={navClass}>Returns</NavLink>
        <NavLink to="/stock-movements" className={navClass}>Stock Movements</NavLink>
        <div className="nav-section">Master Data</div>
        <NavLink to="/categories" className={navClass}>Categories</NavLink>
        <NavLink to="/vendors" className={navClass}>Vendors</NavLink>
        <NavLink to="/branch-offices" className={navClass}>Branch Offices</NavLink>
        <NavLink to="/units" className={navClass}>Units</NavLink>
        {isAdmin && (
          <>
            <div className="nav-section">Administration</div>
            <NavLink to="/users" className={navClass}>Users</NavLink>
            <NavLink to="/audit-log" className={navClass}>Audit Log</NavLink>
          </>
        )}
        <div className="sidebar-footer">
          <div className="user-meta"><strong>{user.username}</strong> ({user.role})</div>
          <NavLink to="/change-password" className={navClass}>Change Password</NavLink>
          <button className="btn btn-sm" style={{ width: "100%", marginTop: 6 }} onClick={() => void logout()}>Sign Out</button>
        </div>
      </aside>
      <main className="main"><Outlet /></main>
    </div>
  );
}
