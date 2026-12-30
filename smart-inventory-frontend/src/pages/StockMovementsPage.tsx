import { useCallback, useEffect, useState } from "react";
import { movementApi } from "../api/endpoints";
import type { MovementType, PageResponse, StockMovement } from "../api/types";
import { ErrorAlert } from "../components/ErrorAlert";
import { Pagination } from "../components/Pagination";

const TYPES: MovementType[] = ["RECEIPT", "TRANSFER_OUT", "RETURN_GOOD", "RETURN_REPAIR", "WRITE_OFF", "EXEMPTION", "ADJUSTMENT"];

export function StockMovementsPage() {
  const [pageData, setPageData] = useState<PageResponse<StockMovement> | null>(null);
  const [page, setPage] = useState(0);
  const [movementType, setMovementType] = useState("");
  const [fromDate, setFromDate] = useState("");
  const [toDate, setToDate] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);

  const load = useCallback(async () => {
    setLoading(true); setError(null);
    try {
      setPageData(await movementApi.list({
        page, size: 20,
        movementType: movementType || undefined,
        fromDate: fromDate || undefined,
        toDate: toDate || undefined,
      }));
    } catch (e) { setError(e); } finally { setLoading(false); }
  }, [page, movementType, fromDate, toDate]);

  useEffect(() => { void load(); }, [load]);

  return (
    <div>
      <div className="page-header"><h2>Stock Movements</h2></div>
      <ErrorAlert error={error} />
      <div className="card">
        <div className="filters">
          <div className="field"><label>Movement Type</label>
            <select value={movementType} onChange={(e) => { setMovementType(e.target.value); setPage(0); }}>
              <option value="">All</option>
              {TYPES.map((t) => <option key={t} value={t}>{t}</option>)}
            </select>
          </div>
          <div className="field"><label>From</label><input type="date" value={fromDate} onChange={(e) => { setFromDate(e.target.value); setPage(0); }} /></div>
          <div className="field"><label>To</label><input type="date" value={toDate} onChange={(e) => { setToDate(e.target.value); setPage(0); }} /></div>
        </div>
        {loading ? <div className="empty">Loading...</div> : !pageData || pageData.content.length === 0 ? <div className="empty">No movements found.</div> : (
          <>
            <table>
              <thead><tr><th>When (UTC)</th><th>Lot</th><th>Type</th><th>On-Hand Δ</th><th>Repair Δ</th><th>Write-Off Δ</th><th>Exempt Δ</th><th>Document</th><th>By</th><th>Note</th></tr></thead>
              <tbody>
                {pageData.content.map((m) => (
                  <tr key={m.id}>
                    <td>{m.createdAt.replace("T", " ").slice(0, 19)}</td>
                    <td>{m.stockLotName} (#{m.stockLotId})</td>
                    <td><span className="badge badge-blue">{m.movementType}</span></td>
                    <td>{m.quantityDelta}</td><td>{m.repairDelta}</td><td>{m.writtenOffDelta}</td><td>{m.exemptDelta}</td>
                    <td>{m.documentType ? m.documentType + " #" + (m.documentId ?? "") : "-"}</td>
                    <td>{m.createdByUsername ?? "-"}</td>
                    <td>{m.note ?? ""}</td>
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
