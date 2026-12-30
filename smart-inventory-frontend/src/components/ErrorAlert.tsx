import { ApiError } from "../api/client";

export function ErrorAlert({ error }: { error: unknown }) {
  if (!error) return null;
  const message = error instanceof Error ? error.message : String(error);
  const refId = error instanceof ApiError ? error.referenceId : undefined;
  return (
    <div className="alert alert-error" role="alert">
      {message}
      {refId && <span className="ref">Reference ID: {refId}</span>}
    </div>
  );
}
