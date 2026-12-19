import { useMemo, useState } from "react";
import { api, getUser, saveSession } from "./api";
import { useFlash } from "./ui";

function validate(values) {
  const errors = {};
  if (!values.currentPassword) {
    errors.currentPassword = "Enter your current password";
  }
  if (!values.newUsername.trim()) {
    errors.newUsername = "Enter a new username";
  }
  if (!values.newPassword) {
    errors.newPassword = "Enter a new password";
  }
  if (!values.confirmPassword) {
    errors.confirmPassword = "Confirm the new password";
  } else if (values.newPassword !== values.confirmPassword) {
    errors.confirmPassword = "New password and confirmation do not match";
  }
  return errors;
}

function Field({ id, label, hint, error, className, children }) {
  return (
    <div className={`field${className ? ` ${className}` : ""}`}>
      <label htmlFor={id}>{label}</label>
      {children}
      {hint && !error && <span className="field-hint">{hint}</span>}
      {error && <span className="field-error" id={`${id}-error`}>{error}</span>}
    </div>
  );
}

export default function PasswordForm({ onSuccess }) {
  const flash = useFlash();
  const signedInAs = getUser();
  const [form, setForm] = useState({
    currentPassword: "",
    newUsername: signedInAs,
    newPassword: "",
    confirmPassword: "",
  });
  const [showSecrets, setShowSecrets] = useState(false);
  const [busy, setBusy] = useState(false);
  const [submitted, setSubmitted] = useState(false);

  const errors = useMemo(() => validate(form), [form]);
  const confirmMismatch = Boolean(form.confirmPassword && form.newPassword !== form.confirmPassword);
  const confirmMatch = Boolean(form.confirmPassword && form.newPassword === form.confirmPassword);

  function setField(key, value) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function resetForm(username = getUser()) {
    setForm({
      currentPassword: "",
      newUsername: username,
      newPassword: "",
      confirmPassword: "",
    });
    setSubmitted(false);
  }

  async function submit(event) {
    event.preventDefault();
    setSubmitted(true);
    flash.clear();
    if (Object.keys(validate(form)).length > 0) {
      return;
    }
    setBusy(true);
    try {
      const data = await api("/api/auth/change-password", {
        method: "POST",
        body: {
          currentUsername: getUser(),
          currentPassword: form.currentPassword,
          newUsername: form.newUsername.trim(),
          newPassword: form.newPassword,
          confirmPassword: form.confirmPassword,
        },
      });
      saveSession(data.token, data.username);
      flash.ok(`Credentials updated. Signed in as ${data.username}`);
      resetForm(data.username);
      onSuccess?.(data);
    } catch (err) {
      flash.error(err.message);
    } finally {
      setBusy(false);
    }
  }

  const secretType = showSecrets ? "text" : "password";

  return (
    <form onSubmit={submit} noValidate>
      {flash.view}
      <p className="muted" style={{ marginTop: 0 }}>
        Confirm the signed-in operator with the current password. The new password must be entered twice.
      </p>
      <div className="form-grid">
        <Field id="current-username" label="Current username" hint="Locked to the signed-in operator">
          <input
            id="current-username"
            value={getUser()}
            readOnly
            aria-readonly="true"
            className="readonly"
            autoComplete="username"
          />
        </Field>
        <Field
          id="current-password"
          label="Current password"
          error={submitted ? errors.currentPassword : ""}
        >
          <input
            id="current-password"
            type={secretType}
            value={form.currentPassword}
            onChange={(e) => setField("currentPassword", e.target.value)}
            autoComplete="current-password"
            className={submitted && errors.currentPassword ? "invalid" : ""}
            aria-invalid={submitted && !!errors.currentPassword}
            aria-describedby={submitted && errors.currentPassword ? "current-password-error" : undefined}
          />
        </Field>
        <Field
          id="new-username"
          label="New username"
          error={submitted ? errors.newUsername : ""}
        >
          <input
            id="new-username"
            value={form.newUsername}
            onChange={(e) => setField("newUsername", e.target.value)}
            autoComplete="off"
            className={submitted && errors.newUsername ? "invalid" : ""}
            aria-invalid={submitted && !!errors.newUsername}
          />
        </Field>
        <Field
          id="new-password"
          label="New password"
          error={submitted ? errors.newPassword : ""}
        >
          <input
            id="new-password"
            type={secretType}
            value={form.newPassword}
            onChange={(e) => setField("newPassword", e.target.value)}
            autoComplete="new-password"
            className={submitted && errors.newPassword ? "invalid" : ""}
            aria-invalid={submitted && !!errors.newPassword}
          />
        </Field>
        <Field
          id="confirm-password"
          className="span-2"
          label="Confirm new password"
          error={confirmMismatch ? "Passwords do not match" : submitted ? errors.confirmPassword : ""}
        >
          <input
            id="confirm-password"
            type={secretType}
            value={form.confirmPassword}
            onChange={(e) => setField("confirmPassword", e.target.value)}
            autoComplete="new-password"
            className={confirmMismatch || (submitted && errors.confirmPassword) ? "invalid" : ""}
            aria-invalid={confirmMismatch}
          />
          {confirmMatch && <span className="field-ok">Passwords match</span>}
        </Field>
      </div>
      <div className="actions" style={{ marginTop: 16 }}>
        <button className="btn copper" disabled={busy} type="submit">
          {busy ? "Saving…" : "Save credentials"}
        </button>
        <button className="btn ghost" type="button" onClick={() => setShowSecrets((value) => !value)}>
          {showSecrets ? "Hide passwords" : "Show passwords"}
        </button>
        <button
          className="btn ghost"
          type="button"
          onClick={() => {
            resetForm();
            flash.clear();
          }}
        >
          Reset
        </button>
      </div>
    </form>
  );
}
