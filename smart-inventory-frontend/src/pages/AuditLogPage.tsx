import { useCallback, useEffect, useState } from "react";
import { auditApi } from "../api/endpoints";
import type { AuditEvent, PageResponse } from "../api/types";
import { ErrorAlert } from "../components/ErrorAlert";
import { Pagination } from "../components/Pagination";

export function AuditLogPage() {
  const [pageData, setPageData] = useState<PageResponse<AuditEvent> | null>(null);
  const [page, setPage] = useState(0);
  const [action, setAction] = useState("");
  const [entityType, setEntityType] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);

  const load = useCallback(async () => {
    setLoading(true); setError(null);
    try {
      setPageData(await auditApi.list({
        page, size: 20,
        action: action.trim() || undefined,
        entityType: entityType.trim() || undefined,
      }));
    } catch (e) { setError(e); } finally { setLoading(false); }
  }, [page, action, entityType]);

  useEffect(() => { void load(); }, [load]);

  return (
    <div>
      <div className="page-header"><h2>Audit Log</h2></div>
      <ErrorAlert error={error} />
      <div className="card">
        <div className="filters">
          <div className="field"><label>Action</label><input value={action} onChange={(e) => { setAction(e.target.value); setPage(0); }} placeholder="e.g. TRANSFER_CREATE" /></div>
          <div className="field"><label>Entity Type</label><input value={entityType} onChange={(e) => { setEntityType(e.target.value); setPage(0); }} placeholder="e.g. STOCK_LOT" /></div>
        </div>
        {loading ? <div className="empty">Loading...</div> : !pageData || pageData.content.length === 0 ? <div className="empty">No audit events found.</div> : (
          <>
            <table>
              <thead><tr><th>When (UTC)</th><th>Actor</th><th>Action</th><th>Entity</th><th>IP</th><th>Changed Fields</th></tr></thead>
              <tbody>
                {pageData.content.map((e) => (
                  <tr key={e.id}>
                    <td>{e.createdAt.replace("T", " ").slice(0, 19)}</td>
                    <td>{e.actorUsername ?? "-"}</td>
                    <td><span className="badge badge-blue">{e.action}</span></td>
                    <td>{e.entityType}{e.entityId ? " #" + e.entityId : ""}</td>
                    <td>{e.ipAddress ?? "-"}</td>
                    <td><code>{e.detail ?? "-"}</code></td>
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
