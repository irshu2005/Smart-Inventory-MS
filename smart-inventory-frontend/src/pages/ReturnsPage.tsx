import { useCallback, useEffect, useState, type FormEvent } from "react";
import { returnApi, transferApi } from "../api/endpoints";
import type { ItemReturn, PageResponse, ReturnCondition, TransferLine } from "../api/types";
import { useAuth } from "../auth/AuthContext";
import { ErrorAlert } from "../components/ErrorAlert";
import { Pagination } from "../components/Pagination";

interface ReturnDraft { line: TransferLine; quantity: number; condition: ReturnCondition; }
const CONDITIONS: ReturnCondition[] = ["GOOD", "NEEDS_REPAIR", "UNREPAIRABLE", "EXEMPTION"];

export function ReturnsPage() {
  const { user } = useAuth();
  const canWrite = user?.role === "ADMIN" || user?.role === "STOREKEEPER";

  const [openLines, setOpenLines] = useState<TransferLine[]>([]);
  const [pageData, setPageData] = useState<PageResponse<ItemReturn> | null>(null);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const [returnNumber, setReturnNumber] = useState("");
  const [returnDate, setReturnDate] = useState(new Date().toISOString().slice(0, 10));
  const [selectedLineId, setSelectedLineId] = useState("");
  const [qty, setQty] = useState("1");
  const [condition, setCondition] = useState<ReturnCondition>("GOOD");
  const [drafts, setDrafts] = useState<ReturnDraft[]>([]);
  const [saving, setSaving] = useState(false);
  const [fReturnNo, setFReturnNo] = useState("");
  const [fCondition, setFCondition] = useState("");
  const [fFrom, setFFrom] = useState("");
  const [fTo, setFTo] = useState("");
  const [exporting, setExporting] = useState(false);

  const loadOpen = useCallback(async () => {
    const res = await transferApi.openLines({ size: 100, returnableOnly: true });
    setOpenLines(res.content);
  }, []);

  const load = useCallback(async () => {
    setLoading(true); setError(null);
    try { setPageData(await returnApi.list({ page, size: 20, returnNumber: fReturnNo.trim() || undefined, condition: fCondition || undefined, fromDate: fFrom || undefined, toDate: fTo || undefined })); }
    catch (e) { setError(e); } finally { setLoading(false); }
  }, [page, fReturnNo, fCondition, fFrom, fTo]);

  useEffect(() => { void loadOpen().catch(setError); }, [loadOpen]);
  useEffect(() => { void load(); }, [load]);

  function historyFilters() {
    return {
      returnNumber: fReturnNo.trim() || undefined,
      condition: fCondition || undefined,
      fromDate: fFrom || undefined,
      toDate: fTo || undefined,
    };
  }

  async function onExport() {
    setExporting(true); setError(null);
    try {
      const blob = await returnApi.exportXlsx(historyFilters());
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url; a.download = "returns.xlsx"; a.click();
      URL.revokeObjectURL(url);
    } catch (err) { setError(err); } finally { setExporting(false); }
  }

  function addDraft() {
    setError(null);
    const tl = openLines.find((l) => l.id === Number(selectedLineId));
    const q = Number(qty);
    if (!tl) { setError(new Error("Select an open returnable transfer line.")); return; }
    const alreadyQueued = drafts.filter((d) => d.line.id === tl.id).reduce((s, d) => s + d.quantity, 0);
    if (!Number.isInteger(q) || q < 1 || q + alreadyQueued > tl.outstandingQuantity) {
      setError(new Error("Return quantity exceeds remaining outstanding (" + (tl.outstandingQuantity - alreadyQueued) + ")."));
      return;
    }
    setDrafts([...drafts, { line: tl, quantity: q, condition }]);
    setSelectedLineId(""); setQty("1"); setCondition("GOOD");
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault(); setError(null); setSuccess(null);
    if (!returnNumber.trim() || drafts.length === 0) {
      setError(new Error("Return number and at least one return line are required."));
      return;
    }
    setSaving(true);
    try {
      await returnApi.create({
        returnNumber: returnNumber.trim(),
        returnDate,
        lines: drafts.map((d) => ({ transferLineId: d.line.id, quantity: d.quantity, condition: d.condition })),
      });
      setSuccess("Return " + returnNumber.trim() + " recorded.");
      setReturnNumber(""); setDrafts([]);
      await Promise.all([load(), loadOpen()]);
    } catch (err) { setError(err); } finally { setSaving(false); }
  }

  return (
    <div>
            <div className="page-header">
        <h2>Item Returns</h2>
        <button className="btn" disabled={exporting} onClick={() => void onExport()}>{exporting ? "Exporting..." : "Export Excel (.xlsx)"}</button>
      </div>
      <ErrorAlert error={error} />
      {success && <div className="alert alert-success">{success}</div>}

      {canWrite && (
        <div className="card">
          <h3>Record Return (Returnable Categories Only)</h3>
          <form onSubmit={(e) => void onSubmit(e)}>
            <div className="form-grid" style={{ marginBottom: 12 }}>
              <div className="field"><label>Return Number *</label><input value={returnNumber} onChange={(e) => setReturnNumber(e.target.value)} maxLength={64} required /></div>
              <div className="field"><label>Return Date *</label><input type="date" value={returnDate} onChange={(e) => setReturnDate(e.target.value)} required /></div>
            </div>

            <div className="filters" style={{ borderTop: "1px solid var(--border)", paddingTop: 12 }}>
              <div className="field" style={{ flex: 1, minWidth: 260 }}>
                <label>Open Transfer Line</label>
                <select value={selectedLineId} onChange={(e) => setSelectedLineId(e.target.value)}>
                  <option value="">Select open returnable line</option>
                  {openLines.map((l) => (
                    <option key={l.id} value={l.id}>
                      {l.requestNumber} | {l.branchOfficeName} | {l.stockLotName} (Outstanding: {l.outstandingQuantity} {l.unitName})
                    </option>
                  ))}
                </select>
              </div>
              <div className="field"><label>Qty</label><input type="number" min="1" style={{ width: 80 }} value={qty} onChange={(e) => setQty(e.target.value)} /></div>
              <div className="field"><label>Condition</label>
                <select value={condition} onChange={(e) => setCondition(e.target.value as ReturnCondition)}>
                  {CONDITIONS.map((c) => <option key={c} value={c}>{c}</option>)}
                </select>
              </div>
              <button type="button" className="btn" onClick={addDraft}>+ Add Line</button>
            </div>

            {drafts.length > 0 && (
              <table style={{ marginBottom: 12 }}>
                <thead><tr><th>Transfer #</th><th>Branch</th><th>Lot</th><th>Qty</th><th>Condition</th><th>Action</th></tr></thead>
                <tbody>
                  {drafts.map((d, idx) => (
                    <tr key={idx}>
                      <td>{d.line.requestNumber}</td><td>{d.line.branchOfficeName}</td><td>{d.line.stockLotName}</td>
                      <td>{d.quantity}</td><td><span className="badge badge-blue">{d.condition}</span></td>
                      <td><button type="button" className="btn btn-sm" onClick={() => setDrafts(drafts.filter((_, i) => i !== idx))}>Remove</button></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}

            <button className="btn btn-primary" disabled={saving || drafts.length === 0}>
              {saving ? "Submitting..." : "Submit Return (" + drafts.length + " lines)"}
            </button>
          </form>
        </div>
      )}

      <div className="card">
        <h3>Return History</h3>
        <div className="filters">
          <div className="field"><label>Return Number</label><input value={fReturnNo} onChange={(e) => { setFReturnNo(e.target.value); setPage(0); }} /></div>
          <div className="field"><label>Condition</label>
            <select value={fCondition} onChange={(e) => { setFCondition(e.target.value); setPage(0); }}>
              <option value="">All</option>
              {CONDITIONS.map((c) => <option key={c} value={c}>{c}</option>)}
            </select>
          </div>
          <div className="field"><label>From</label><input type="date" value={fFrom} onChange={(e) => { setFFrom(e.target.value); setPage(0); }} /></div>
          <div className="field"><label>To</label><input type="date" value={fTo} onChange={(e) => { setFTo(e.target.value); setPage(0); }} /></div>
        </div>
        {loading ? <div className="empty">Loading...</div> : !pageData || pageData.content.length === 0 ? <div className="empty">No returns found.</div> : (
          <>
            <table>
              <thead><tr><th>Return #</th><th>Date</th><th>By</th><th>Lines</th></tr></thead>
              <tbody>
                {pageData.content.map((r) => (
                  <tr key={r.id}>
                    <td><strong>{r.returnNumber}</strong></td>
                    <td>{r.returnDate}</td>
                    <td>{r.createdByUsername}</td>
                    <td>
                      {r.lines.map((l) => (
                        <div key={l.id}>
                          {l.stockLotName} ({l.branchOfficeName}, {l.requestNumber}): {l.quantity} {l.unitName}{" "}
                          <span className="badge badge-blue">{l.condition}</span>
                        </div>
                      ))}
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
