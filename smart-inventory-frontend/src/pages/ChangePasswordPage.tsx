import { useState, type FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { authApi } from "../api/endpoints";
import { useAuth } from "../auth/AuthContext";
import { ErrorAlert } from "../components/ErrorAlert";

export function ChangePasswordPage() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [error, setError] = useState<unknown>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSuccess(null);
    if (newPassword.length < 12 || newPassword.length > 128) {
      setError(new Error("New password must be 12 to 128 characters."));
      return;
    }
    if (user && newPassword.toLowerCase() === user.username.toLowerCase()) {
      setError(new Error("New password must not match your username."));
      return;
    }
    if (newPassword !== confirmPassword) {
      setError(new Error("Passwords do not match."));
      return;
    }
    setBusy(true);
    try {
      await authApi.changePassword(currentPassword, newPassword);
      setSuccess("Password changed. Please sign in again with your new password.");
      await logout();
      navigate("/login", { replace: true });
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div style={{ maxWidth: 460 }}>
      <div className="page-header"><h2>Change Password</h2></div>
      {user?.mustChangePassword && (
        <div className="alert alert-error">You must change your password before using the application.</div>
      )}
      <ErrorAlert error={error} />
      {success && <div className="alert alert-success">{success}</div>}
      <div className="card">
        <form onSubmit={(e) => void onSubmit(e)}>
          <div className="field" style={{ marginBottom: 12 }}>
            <label>Current Password</label>
            <input type="password" value={currentPassword} onChange={(e) => setCurrentPassword(e.target.value)} required maxLength={128} />
          </div>
          <div className="field" style={{ marginBottom: 12 }}>
            <label>New Password (12-128 chars)</label>
            <input type="password" value={newPassword} onChange={(e) => setNewPassword(e.target.value)} required minLength={12} maxLength={128} />
          </div>
          <div className="field" style={{ marginBottom: 16 }}>
            <label>Confirm New Password</label>
            <input type="password" value={confirmPassword} onChange={(e) => setConfirmPassword(e.target.value)} required minLength={12} maxLength={128} />
          </div>
          <button className="btn btn-primary" disabled={busy}>{busy ? "Updating..." : "Update Password"}</button>
        </form>
      </div>
    </div>
  );
}
