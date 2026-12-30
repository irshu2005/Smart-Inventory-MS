import { useCallback, useEffect, useState, type FormEvent } from "react";
import { userApi } from "../api/endpoints";
import type { ManagedUser, PageResponse, Role } from "../api/types";
import { ErrorAlert } from "../components/ErrorAlert";
import { Pagination } from "../components/Pagination";

const ROLES: Role[] = ["ADMIN", "STOREKEEPER", "AUDITOR"];

export function UsersPage() {
  const [pageData, setPageData] = useState<PageResponse<ManagedUser> | null>(null);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [role, setRole] = useState<Role>("STOREKEEPER");
  const [saving, setSaving] = useState(false);

  const [resetId, setResetId] = useState<number | null>(null);
  const [resetPwd, setResetPwd] = useState("");

  const load = useCallback(async () => {
    setLoading(true); setError(null);
    try { setPageData(await userApi.list({ page, size: 20 })); }
    catch (e) { setError(e); } finally { setLoading(false); }
  }, [page]);

  useEffect(() => { void load(); }, [load]);

  async function onCreate(e: FormEvent) {
    e.preventDefault(); setError(null); setSuccess(null);
    if (password.length < 12 || password.length > 128) {
      setError(new Error("Password must be 12 to 128 characters.")); return;
    }
    setSaving(true);
    try {
      await userApi.create({ username: username.trim(), password, role, mustChangePassword: true });
      setSuccess("User created (password change required on first login).");
      setUsername(""); setPassword(""); setRole("STOREKEEPER");
      await load();
    } catch (err) { setError(err); } finally { setSaving(false); }
  }

  async function onUpdate(u: ManagedUser, newRole: Role, newActive: boolean) {
    setError(null); setSuccess(null);
    try {       if (newRole !== u.role) await userApi.update(u.id, { role: newRole, active: u.active });
      if (newActive !== u.active) {
        if (newActive) await userApi.activate(u.id);
        else await userApi.deactivate(u.id);
      } await load(); }
    catch (err) { setError(err); }
  }

  async function onReset(e: FormEvent) {
    e.preventDefault();
    if (!resetId) return;
    setError(null); setSuccess(null);
    try {
      await userApi.resetPassword(resetId, resetPwd);
      setSuccess("Password reset and sessions revoked.");
      setResetId(null); setResetPwd("");
      await load();
    } catch (err) { setError(err); }
  }

  async function onUnlock(u: ManagedUser) {
    setError(null); setSuccess(null);
    try { await userApi.unlock(u.id); setSuccess("Account unlocked."); await load(); }
    catch (err) { setError(err); }
  }

  return (
    <div>
      <div className="page-header"><h2>User Management</h2></div>
      <ErrorAlert error={error} />
      {success && <div className="alert alert-success">{success}</div>}

      <div className="card">
        <h3>Create User</h3>
        <form onSubmit={(e) => void onCreate(e)}>
          <div className="form-grid" style={{ marginBottom: 12 }}>
            <div className="field"><label>Username *</label><input value={username} onChange={(e) => setUsername(e.target.value)} maxLength={64} required /></div>
            <div className="field"><label>Temporary Password (12-128 chars) *</label><input type="password" value={password} onChange={(e) => setPassword(e.target.value)} minLength={12} maxLength={128} required /></div>
            <div className="field"><label>Role *</label>
              <select value={role} onChange={(e) => setRole(e.target.value as Role)}>
                {ROLES.map((r) => <option key={r} value={r}>{r}</option>)}
              </select>
            </div>
          </div>
          <button className="btn btn-primary" disabled={saving}>{saving ? "Creating..." : "Create User"}</button>
        </form>
      </div>

      {resetId && (
        <div className="card">
          <h3>Reset Password for User #{resetId}</h3>
          <form onSubmit={(e) => void onReset(e)} className="filters">
            <div className="field"><label>New Temporary Password (12-128 chars)</label><input type="password" value={resetPwd} onChange={(e) => setResetPwd(e.target.value)} minLength={12} maxLength={128} required /></div>
            <button className="btn btn-primary">Confirm Reset</button>
            <button type="button" className="btn" onClick={() => { setResetId(null); setResetPwd(""); }}>Cancel</button>
          </form>
        </div>
      )}

      <div className="card">
        {loading ? <div className="empty">Loading...</div> : !pageData || pageData.content.length === 0 ? <div className="empty">No users found.</div> : (
          <>
            <table>
              <thead><tr><th>Username</th><th>Role</th><th>Status</th><th>Must Change Pwd</th><th>Lockout</th><th>Actions</th></tr></thead>
              <tbody>
                {pageData.content.map((u) => (
                  <tr key={u.id}>
                    <td><strong>{u.username}</strong></td>
                    <td>
                      <select value={u.role} onChange={(e) => void onUpdate(u, e.target.value as Role, u.active)}>
                        {ROLES.map((r) => <option key={r} value={r}>{r}</option>)}
                      </select>
                    </td>
                    <td><span className={u.active ? "badge badge-green" : "badge badge-red"}>{u.active ? "Active" : "Inactive"}</span></td>
                    <td>{u.mustChangePassword ? "Yes" : "No"}</td>
                    <td>{u.lockedUntil ? "Locked (" + u.failedAttemptCount + ")" : u.failedAttemptCount > 0 ? u.failedAttemptCount + " fails" : "OK"}</td>
                    <td className="actions">
                      <button className="btn btn-sm" onClick={() => void onUpdate(u, u.role, !u.active)}>{u.active ? "Deactivate" : "Activate"}</button>
                      <button className="btn btn-sm" onClick={() => { setResetId(u.id); setResetPwd(""); }}>Reset Pwd</button>
                      {(u.lockedUntil || u.failedAttemptCount > 0) && <button className="btn btn-sm" onClick={() => void onUnlock(u)}>Unlock</button>}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            <Pagination page={pageData.page} totalPages={pageData.totalPages} totalElements={pageData.totalElements} onPageChange={setPage} />
          </>
        )}
      </div>
    </div>
  );
}
