import { useEffect, useMemo, useState } from "react";
import { createPortal } from "react-dom";
import { useNavigate } from "react-router-dom";
import { api, clearSession, getLoginAt, getUser, readTokenClaims } from "./api";
import PasswordForm from "./PasswordForm";

function initials(name) {
  const parts = String(name || "OP").trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) {
    return "OP";
  }
  if (parts.length === 1) {
    return parts[0].slice(0, 2).toUpperCase();
  }
  return (parts[0][0] + parts[1][0]).toUpperCase();
}

function formatDateTime(value) {
  if (!value) {
    return "—";
  }
  const date = value instanceof Date ? value : new Date(value);
  if (Number.isNaN(date.getTime())) {
    return "—";
  }
  return date.toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" });
}

function formatRemaining(ms) {
  if (ms <= 0) {
    return "Expired";
  }
  const totalMinutes = Math.round(ms / 60000);
  const hours = Math.floor(totalMinutes / 60);
  const minutes = totalMinutes % 60;
  if (hours <= 0) {
    return `${minutes} min left`;
  }
  return `${hours}h ${minutes}m left`;
}

function Modal({ title, kicker, onClose, children, footer }) {
  useEffect(() => {
    const previous = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    return () => {
      document.body.style.overflow = previous;
    };
  }, []);

  return createPortal(
    <div className="modal-backdrop" onMouseDown={(event) => event.target === event.currentTarget && onClose()}>
      <div className="modal-card" role="dialog" aria-modal="true" aria-labelledby="modal-title">
        <div className="modal-head">
          <div>
            {kicker && <div className="page-kicker">{kicker}</div>}
            <h2 id="modal-title">{title}</h2>
          </div>
          <button className="icon-btn" type="button" onClick={onClose} aria-label="Close">
            ×
          </button>
        </div>
        <div className="modal-body">{children}</div>
        {footer && <div className="modal-foot">{footer}</div>}
      </div>
    </div>,
    document.body
  );
}

export default function ProfileMenu() {
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const [modal, setModal] = useState(null);
  const [copied, setCopied] = useState(false);
  const [profile, setProfile] = useState(null);
  const [tick, setTick] = useState(Date.now());
  const username = getUser() || profile?.username || "Operator";

  useEffect(() => {
    api("/api/auth/me")
      .then(setProfile)
      .catch(() => setProfile(null));
  }, [username]);

  useEffect(() => {
    const timer = window.setInterval(() => setTick(Date.now()), 30000);
    return () => window.clearInterval(timer);
  }, []);

  useEffect(() => {
    function onKey(event) {
      if (event.key === "Escape") {
        setModal(null);
        setOpen(false);
      }
    }
    function onClick() {
      setOpen(false);
    }
    window.addEventListener("keydown", onKey);
    window.addEventListener("click", onClick);
    return () => {
      window.removeEventListener("keydown", onKey);
      window.removeEventListener("click", onClick);
    };
  }, []);

  const claims = useMemo(() => readTokenClaims(), [username, tick, modal]);
  const expiresAt = claims?.exp ? new Date(claims.exp * 1000) : null;
  const issuedAt = claims?.iat ? new Date(claims.iat * 1000) : getLoginAt();
  const remaining = expiresAt ? formatRemaining(expiresAt.getTime() - tick) : "Session active";

  function openModal(next) {
    setOpen(false);
    setModal(next);
  }

  async function copyUsername() {
    try {
      await navigator.clipboard.writeText(username);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1600);
    } catch {
      setCopied(false);
    }
  }

  function logout() {
    clearSession();
    navigate("/login");
  }

  return (
    <div className="profile-wrap" onClick={(event) => event.stopPropagation()}>
      <button
        className={`profile-btn${open ? " open" : ""}`}
        type="button"
        aria-haspopup="menu"
        aria-expanded={open}
        onClick={() => setOpen((value) => !value)}
      >
        <span className="avatar">{initials(username)}</span>
        <span className="profile-copy">
          <strong>{username}</strong>
          <small>Warehouse operator</small>
        </span>
        <span className="profile-caret" aria-hidden="true">▾</span>
      </button>

      {open && (
        <div className="profile-menu" role="menu">
          <div className="profile-menu-head">
            <span className="avatar lg">{initials(username)}</span>
            <div>
              <strong>{username}</strong>
              <div className="muted">{profile?.role || "Warehouse operator"}</div>
              <span className={`status-dot${profile?.active === false ? " off" : ""}`}>
                {profile?.active === false ? "Inactive" : "Active session"}
              </span>
            </div>
          </div>
          <button type="button" role="menuitem" onClick={() => openModal("account")}>Account details</button>
          <button type="button" role="menuitem" onClick={() => openModal("security")}>Change password</button>
          <button type="button" role="menuitem" onClick={() => openModal("session")}>Session & security</button>
          <button type="button" role="menuitem" onClick={() => openModal("about")}>About this ledger</button>
          <div className="menu-sep" />
          <button type="button" role="menuitem" className="danger-item" onClick={() => openModal("signout")}>
            Sign out
          </button>
        </div>
      )}

      {modal === "account" && (
        <Modal kicker="Profile" title="Account details" onClose={() => setModal(null)}>
          <dl className="detail-list">
            <div>
              <dt>Operator</dt>
              <dd>
                {username}
                <button className="btn ghost compact" type="button" onClick={copyUsername}>
                  {copied ? "Copied" : "Copy"}
                </button>
              </dd>
            </div>
            <div>
              <dt>Role</dt>
              <dd>{profile?.role || "Warehouse operator"}</dd>
            </div>
            <div>
              <dt>Status</dt>
              <dd>{profile?.active === false ? "Inactive" : "Active"}</dd>
            </div>
            <div>
              <dt>Last sign-in</dt>
              <dd>{formatDateTime(profile?.lastLoginDate || issuedAt)}</dd>
            </div>
            <div>
              <dt>Profile updated</dt>
              <dd>{formatDateTime(profile?.lastModifiedDate)}</dd>
            </div>
          </dl>
        </Modal>
      )}

      {modal === "security" && (
        <Modal kicker="Security" title="Change username / password" onClose={() => setModal(null)}>
          <PasswordForm
            onSuccess={(data) => {
              setProfile((current) => ({ ...(current || {}), username: data.username }));
            }}
          />
        </Modal>
      )}

      {modal === "session" && (
        <Modal kicker="Security" title="Session & security" onClose={() => setModal(null)}>
          <dl className="detail-list">
            <div>
              <dt>Signed in</dt>
              <dd>{formatDateTime(getLoginAt() || issuedAt)}</dd>
            </div>
            <div>
              <dt>Token expires</dt>
              <dd>{expiresAt ? `${formatDateTime(expiresAt)} · ${remaining}` : remaining}</dd>
            </div>
            <div>
              <dt>Channel</dt>
              <dd>JWT bearer · local ledger</dd>
            </div>
            <div>
              <dt>Browser lock</dt>
              <dd>This device only. Sign out when you leave the warehouse desk.</dd>
            </div>
          </dl>
        </Modal>
      )}

      {modal === "about" && (
        <Modal kicker="Smart Inventory" title="About this ledger" onClose={() => setModal(null)}>
          <p className="muted">
            A production web console for purchase stock, official transfers, and returns — the same
            warehouse rules as the original desktop system, now in a single-operator web ledger.
          </p>
          <dl className="detail-list">
            <div>
              <dt>Product</dt>
              <dd>Smart Inventory MS</dd>
            </div>
            <div>
              <dt>Build</dt>
              <dd>Web 1.0 · API 1.0.0</dd>
            </div>
            <div>
              <dt>Access model</dt>
              <dd>Single operator, SHA-256 credentials, Good-only restock</dd>
            </div>
          </dl>
        </Modal>
      )}

      {modal === "signout" && (
        <Modal
          kicker="Account"
          title="Sign out of the ledger?"
          onClose={() => setModal(null)}
          footer={(
            <>
              <button className="btn ghost" type="button" onClick={() => setModal(null)}>Stay signed in</button>
              <button className="btn danger" type="button" onClick={logout}>Sign out</button>
            </>
          )}
        >
          <p className="muted" style={{ marginTop: 0 }}>
            Open transfers and unsaved forms on this desk will not be kept in this browser tab.
            You can sign back in with the operator credentials.
          </p>
        </Modal>
      )}
    </div>
  );
}
