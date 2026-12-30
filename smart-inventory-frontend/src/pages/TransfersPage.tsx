import { useCallback, useEffect, useState, type FormEvent } from "react";
import { branchApi, stockLotApi, transferApi } from "../api/endpoints";
import type { BranchOffice, PageResponse, StockLot, Transfer } from "../api/types";
import { useAuth } from "../auth/AuthContext";
import { ErrorAlert } from "../components/ErrorAlert";
import { Pagination } from "../components/Pagination";

interface CartItem { lot: StockLot; quantity: number; }

export function TransfersPage() {
  const { user } = useAuth();
  const canWrite = user?.role === "ADMIN" || user?.role === "STOREKEEPER";

  const [branches, setBranches] = useState<BranchOffice[]>([]);
  const [availableLots, setAvailableLots] = useState<StockLot[]>([]);
  const [pageData, setPageData] = useState<PageResponse<Transfer> | null>(null);
  const [page, setPage] = useState(0);
  const [fReqNo, setFReqNo] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const [requestNumber, setRequestNumber] = useState("");
  const [branchOfficeId, setBranchOfficeId] = useState("");
  const [transferDate, setTransferDate] = useState(new Date().toISOString().slice(0, 10));
  const [selectedLotId, setSelectedLotId] = useState("");
  const [addQty, setAddQty] = useState("1");
  const [cart, setCart] = useState<CartItem[]>([]);
  const [saving, setSaving] = useState(false);

  const loadRefs = useCallback(async () => {
    const [b, l] = await Promise.all([
      branchApi.list({ size: 100, active: true }),
      stockLotApi.list({ size: 100, available: true }),
    ]);
    setBranches(b.items);
    setAvailableLots(l.items);
  }, []);

  const load = useCallback(async () => {
    setLoading(true); setError(null);
    try {
      setPageData(await transferApi.list({ page, size: 20, requestNumber: fReqNo.trim() || undefined }));
    } catch (e) { setError(e); } finally { setLoading(false); }
  }, [page, fReqNo]);

  useEffect(() => { void loadRefs().catch(setError); }, [loadRefs]);
  useEffect(() => { void load(); }, [load]);

  function addToCart() {
    setError(null);
    const lot = availableLots.find((l) => l.id === Number(selectedLotId));
    const qty = Number(addQty);
    if (!lot) { setError(new Error("Select a stock lot.")); return; }
    if (!Number.isInteger(qty) || qty < 1 || qty > lot.onHandQuantity) {
      setError(new Error("Quantity must be between 1 and available on-hand (" + lot.onHandQuantity + ")."));
      return;
    }
    if (cart.some((c) => c.lot.id === lot.id)) {
      setError(new Error("This stock lot is already in the transfer cart."));
      return;
    }
    setCart([...cart, { lot, quantity: qty }]);
    setSelectedLotId(""); setAddQty("1");
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault(); setError(null); setSuccess(null);
    if (!requestNumber.trim() || !branchOfficeId || cart.length === 0) {
      setError(new Error("Request number, branch office, and at least one cart item are required."));
      return;
    }
    setSaving(true);
    try {
      await transferApi.create({
        requestNumber: requestNumber.trim(),
        branchOfficeId: Number(branchOfficeId),
        transferDate,
        lines: cart.map((c) => ({ stockLotId: c.lot.id, quantity: c.quantity })),
      });
      setSuccess("Transfer " + requestNumber.trim() + " recorded.");
      setRequestNumber(""); setBranchOfficeId(""); setCart([]);
      await Promise.all([load(), loadRefs()]);
    } catch (err) { setError(err); } finally { setSaving(false); }
  }

  return (
    <div>
      <div className="page-header"><h2>Transfers</h2></div>
      <ErrorAlert error={error} />
      {success && <div className="alert alert-success">{success}</div>}

      {canWrite && (
        <div className="card">
          <h3>Create Transfer (Central Warehouse → Branch Office)</h3>
          <form onSubmit={(e) => void onSubmit(e)}>
            <div className="form-grid" style={{ marginBottom: 12 }}>
              <div className="field"><label>Request Number *</label><input value={requestNumber} onChange={(e) => setRequestNumber(e.target.value)} maxLength={64} required /></div>
              <div className="field"><label>Branch Office *</label>
                <select value={branchOfficeId} onChange={(e) => setBranchOfficeId(e.target.value)} required>
                  <option value="">Select active branch</option>
                  {branches.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
                </select>
              </div>
              <div className="field"><label>Transfer Date *</label><input type="date" value={transferDate} onChange={(e) => setTransferDate(e.target.value)} required /></div>
            </div>

            <div className="filters" style={{ borderTop: "1px solid var(--border)", paddingTop: 12 }}>
              <div className="field" style={{ flex: 1, minWidth: 240 }}>
                <label>Available Stock Lot</label>
                <select value={selectedLotId} onChange={(e) => setSelectedLotId(e.target.value)}>
                  <option value="">Select lot (on-hand &gt; 0)</option>
                  {availableLots.map((l) => (
                    <option key={l.id} value={l.id}>{l.name} — {l.categoryName} (On-hand: {l.onHandQuantity} {l.unitName})</option>
                  ))}
                </select>
              </div>
              <div className="field"><label>Qty</label><input type="number" min="1" style={{ width: 90 }} value={addQty} onChange={(e) => setAddQty(e.target.value)} /></div>
              <button type="button" className="btn" onClick={addToCart}>+ Add to Cart</button>
            </div>

            {cart.length > 0 && (
              <table style={{ marginBottom: 12 }}>
                <thead><tr><th>Lot</th><th>Category</th><th>Available</th><th>Transfer Qty</th><th>Action</th></tr></thead>
                <tbody>
                  {cart.map((c) => (
                    <tr key={c.lot.id}>
                      <td>{c.lot.name}</td><td>{c.lot.categoryName}</td><td>{c.lot.onHandQuantity} {c.lot.unitName}</td>
                      <td>{c.quantity}</td>
                      <td><button type="button" className="btn btn-sm" onClick={() => setCart(cart.filter((x) => x.lot.id !== c.lot.id))}>Remove</button></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}

            <button className="btn btn-primary" disabled={saving || cart.length === 0}>
              {saving ? "Submitting..." : "Submit Transfer (" + cart.length + " lines)"}
            </button>
          </form>
        </div>
      )}

      <div className="card">
        <h3>Transfer History</h3>
        <div className="filters">
          <div className="field"><label>Request Number</label><input value={fReqNo} onChange={(e) => { setFReqNo(e.target.value); setPage(0); }} /></div>
        </div>
        {loading ? <div className="empty">Loading...</div> : !pageData || pageData.items.length === 0 ? <div className="empty">No transfers found.</div> : (
          <>
            <table>
              <thead><tr><th>Request #</th><th>Date</th><th>Branch Office</th><th>By</th><th>Lines</th></tr></thead>
              <tbody>
                {pageData.items.map((t) => (
                  <tr key={t.id}>
                    <td><strong>{t.requestNumber}</strong></td>
                    <td>{t.transferDate}</td>
                    <td>{t.branchOfficeName}</td>
                    <td>{t.createdByUsername}</td>
                    <td>
                      {t.lines.map((l) => (
                        <div key={l.id}>
                          {l.stockLotName}: {l.quantity} {l.unitName} (outstanding: {l.outstandingQuantity},{" "}
                          <span className={l.status === "OPEN" ? "badge badge-blue" : "badge badge-green"}>{l.status}</span>)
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
