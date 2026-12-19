import { useEffect, useState } from "react";
import { NavLink, Outlet } from "react-router-dom";
import ProfileMenu from "./ProfileMenu";

const links = [
  { to: "/", label: "Home", group: "Operations" },
  { to: "/stock", label: "Stock query", group: "Operations" },
  { to: "/items", label: "Item entry", group: "Operations" },
  { to: "/transfers", label: "Transfer", group: "Operations" },
  { to: "/returns", label: "Return", group: "Operations" },
  { to: "/categories", label: "Categories", group: "Initial records" },
  { to: "/vendors", label: "Vendors", group: "Initial records" },
  { to: "/offices", label: "Branch offices", group: "Initial records" },
  { to: "/units", label: "Unit types", group: "Initial records" },
];

function TopBar() {
  const [now, setNow] = useState(() => new Date());

  useEffect(() => {
    const timer = window.setInterval(() => setNow(new Date()), 30000);
    return () => window.clearInterval(timer);
  }, []);

  const dateLabel = now.toLocaleDateString(undefined, {
    weekday: "short",
    day: "2-digit",
    month: "short",
    year: "numeric",
  });
  const timeLabel = now.toLocaleTimeString(undefined, {
    hour: "2-digit",
    minute: "2-digit",
  });

  return (
    <header className="topbar">
      <div className="topbar-meta">
        <span className="topbar-chip">Live ledger</span>
        <span className="topbar-clock">
          {dateLabel}
          <strong>{timeLabel}</strong>
        </span>
      </div>
      <ProfileMenu />
    </header>
  );
}

export default function Layout() {
  const groups = [...new Set(links.map((link) => link.group))];

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="logo">
          <span className="brand-kicker">The Power Minders</span>
          <strong>Smart Inventory</strong>
        </div>
        {groups.map((group) => (
          <div className="nav-group" key={group}>
            <div className="nav-label">{group}</div>
            {links
              .filter((link) => link.group === group)
              .map((link) => (
                <NavLink
                  key={link.to}
                  to={link.to}
                  end={link.to === "/"}
                  className={({ isActive }) => `nav-link${isActive ? " active" : ""}`}
                >
                  {link.label}
                </NavLink>
              ))}
          </div>
        ))}
        <div className="sidebar-foot">
          <div className="muted-on-dark">Single-operator console</div>
          <div>Web 1.0 · Bay 04</div>
        </div>
      </aside>
      <div className="workspace">
        <TopBar />
        <main className="content">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
