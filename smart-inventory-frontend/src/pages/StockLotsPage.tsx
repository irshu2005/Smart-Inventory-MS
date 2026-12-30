import { useCallback, useEffect, useState, type FormEvent } from "react";
import { categoryApi, stockLotApi, unitApi, vendorApi } from "../api/endpoints";
import type { Category, PageResponse, StockLot, Unit, Vendor } from "../api/types";
import { useAuth } from "../auth/AuthContext";
import { ErrorAlert } from "../components/ErrorAlert";
import { Pagination } from "../components/Pagination";

export function StockLotsPage() {
  const { user } = useAuth();
  const canWrite = user?.role === "ADMIN" || user?.role === "STOREKEEPER";

  const [categories, setCategories] = useState<Category[]>([]);
  const [vendors, setVendors] = useState<Vendor[]>([]);
  const [units, setUnits] = useState<Unit[]>([]);

  const [pageData, setPageData] = useState<PageResponse<StockLot> | null>(null);
  const [page, setPage] = useState(0);
  const [fName, setFName] = useState("");
  const [fCategory, setFCategory] = useState("");
  const [fVendor, setFVendor] = useState("");
  const [fYear, setFYear] = useState("");
  const [fRack, setFRack] = useState("");
  const [fAvailable, setFAvailable] = useState(false);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [exporting, setExporting] = useState(false);

  // Form state
  const [editingId, setEditingId] = useState<number | null>(null);
  const [name, setName] = useState("");
  const [categoryId, setCategoryId] = useState("");
  const [vendorId, setVendorId] = useState("");
  const [unitId, setUnitId] = useState("");
  const [purchaseOrderNo, setPurchaseOrderNo] = useState("");
  const [purchaseDate, setPurchaseDate] = useState(new Date().toISOString().slice(0, 10));
  const [rackNo, setRackNo] = useState("");
  const [partsNumber, setPartsNumber] = useState("");
  const [serialNumber, setSerialNumber] = useState("");
  const [rate, setRate] = useState("");
  const [quantity, setQuantity] = useState("1");
  const [attrValues, setAttrValues] = useState<Record<number, string>>({});
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    Promise.all([
      categoryApi.list({ size: 100, active: true }),
      vendorApi.list({ size: 100, active: true }),
      unitApi.list({ size: 100, active: true }),
    ])
      .then(([c, v, u]) => { setCategories(c.content); setVendors(v.content); setUnits(u.content); })
      .catch(setError);
  }, []);

  const currentFilters = useCallback(() => ({
    name: fName.trim() || undefined,
    categoryId: fCategory ? Number(fCategory) : undefined,
    vendorId: fVendor ? Number(fVendor) : undefined,
    year: fYear ? Number(fYear) : undefined,
    rackNo: fRack.trim() || undefined,
    available: fAvailable ? true : undefined,
  }), [fName, fCategory, fVendor, fYear, fRack, fAvailable]);

  const load = useCallback(async () => {
    setLoading(true); setError(null);
    try {
      setPageData(await stockLotApi.list({ page, size: 20, ...currentFilters() }));
    } catch (e) { setError(e); } finally { setLoading(false); }
  }, [page, currentFilters]);

  useEffect(() => { void load(); }, [load]);

  const selectedCategory = categories.find((c) => c.id === Number(categoryId));

  function resetForm() {
    setEditingId(null); setName(""); setCategoryId(""); setVendorId(""); setUnitId("");
    setPurchaseOrderNo(""); setPurchaseDate(new Date().toISOString().slice(0, 10));
    setRackNo(""); setPartsNumber(""); setSerialNumber(""); setRate(""); setQuantity("1"); setAttrValues({});
  }

  function startEdit(lot: StockLot) {
    setEditingId(lot.id); setName(lot.name); setCategoryId(String(lot.categoryId));
    setVendorId(String(lot.vendorId)); setUnitId(String(lot.unitId));
    setPurchaseOrderNo(lot.purchaseOrderNo); setPurchaseDate(lot.purchaseDate);
    setRackNo(lot.rackNo ?? ""); setPartsNumber(lot.partsNumber ?? ""); setSerialNumber(lot.serialNumber ?? "");
    setRate(String(lot.rate)); setQuantity(String(lot.onHandQuantity));
    const map: Record<number, string> = {};
    for (const a of lot.attributes) map[a.position] = a.value;
    setAttrValues(map);
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault(); setError(null);
    const parsedRate = Number(rate);
    const parsedQty = Number(quantity);
    if (!categoryId || !vendorId || !unitId || isNaN(parsedRate) || parsedRate < 0 || !Number.isInteger(parsedQty) || parsedQty < 1) {
      setError(new Error("Please fill all required fields with valid numbers."));
      return;
    }
    const attrs = (selectedCategory?.attributes ?? []).map((_, idx) => ({
      position: idx + 1,
      value: (attrValues[idx + 1] ?? "").trim(),
    }));
    if (attrs.some((a) => !a.value)) {
      setError(new Error("All category specification values are required."));
      return;
    }
    setSaving(true);
    try {
      const payload = {
        name: name.trim(), categoryId: Number(categoryId), vendorId: Number(vendorId), unitId: Number(unitId),
        purchaseOrderNo: purchaseOrderNo.trim(), purchaseDate,
        rackNo: rackNo.trim() || undefined, partsNumber: partsNumber.trim() || undefined,
        serialNumber: serialNumber.trim() || undefined, rate: parsedRate, quantity: parsedQty, attributes: attrs,
      };
      if (editingId) await stockLotApi.update(editingId, payload);
      else await stockLotApi.create(payload);
      resetForm(); await load();
    } catch (err) { setError(err); } finally { setSaving(false); }
  }

  async function onExport() {
    setExporting(true); setError(null);
    try {
      const blob = await stockLotApi.exportXlsx(currentFilters());
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url; a.download = "stock-lots.xlsx"; a.click();
      URL.revokeObjectURL(url);
    } catch (err) { setError(err); } finally { setExporting(false); }
  }

  return (
    <div>
      <div className="page-header">
        <h2>Stock Lots</h2>
        <button className="btn" disabled={exporting} onClick={() => void onExport()}>
          {exporting ? "Exporting..." : "Export Excel (.xlsx)"}
        </button>
      </div>
      <ErrorAlert error={error} />

      {canWrite && (
        <div className="card">
          <h3>{editingId ? "Edit Stock Lot #" + editingId : "Record Purchase Lot"}</h3>
          <form onSubmit={(e) => void onSubmit(e)}>
            <div className="form-grid" style={{ marginBottom: 12 }}>
              <div className="field"><label>Item Name *</label><input value={name} onChange={(e) => setName(e.target.value)} maxLength={200} required /></div>
              <div className="field"><label>Category *</label>
                <select value={categoryId} onChange={(e) => { setCategoryId(e.target.value); setAttrValues({}); }} required>
                  <option value="">Select category</option>
                  {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
                </select>
              </div>
              <div className="field"><label>Vendor *</label>
                <select value={vendorId} onChange={(e) => setVendorId(e.target.value)} required>
                  <option value="">Select vendor</option>
                  {vendors.map((v) => <option key={v.id} value={v.id}>{v.name}</option>)}
                </select>
              </div>
              <div className="field"><label>Unit *</label>
                <select value={unitId} onChange={(e) => setUnitId(e.target.value)} required>
                  <option value="">Select unit</option>
                  {units.map((u) => <option key={u.id} value={u.id}>{u.name}</option>)}
                </select>
              </div>
              <div className="field"><label>PO Number *</label><input value={purchaseOrderNo} onChange={(e) => setPurchaseOrderNo(e.target.value)} maxLength={64} required /></div>
              <div className="field"><label>Purchase Date *</label><input type="date" value={purchaseDate} onChange={(e) => setPurchaseDate(e.target.value)} required /></div>
              <div className="field"><label>Rate *</label><input type="number" step="0.01" min="0" value={rate} onChange={(e) => setRate(e.target.value)} required /></div>
              <div className="field"><label>Quantity *</label><input type="number" min="1" value={quantity} onChange={(e) => setQuantity(e.target.value)} required /></div>
              <div className="field"><label>Rack No</label><input value={rackNo} onChange={(e) => setRackNo(e.target.value)} maxLength={64} /></div>
              <div className="field"><label>Parts Number</label><input value={partsNumber} onChange={(e) => setPartsNumber(e.target.value)} maxLength={64} /></div>
              <div className="field"><label>Serial Number</label><input value={serialNumber} onChange={(e) => setSerialNumber(e.target.value)} maxLength={64} /></div>
            </div>
            {selectedCategory && selectedCategory.attributes.length > 0 && (
              <div className="form-grid" style={{ marginBottom: 12 }}>
                {selectedCategory.attributes.map((label, idx) => (
                  <div className="field" key={idx}>
                    <label>{label} *</label>
                    <input value={attrValues[idx + 1] ?? ""} maxLength={255} required onChange={(e) => setAttrValues({ ...attrValues, [idx + 1]: e.target.value })} />
                  </div>
                ))}
              </div>
            )}
            <div className="actions">
              <button className="btn btn-primary" disabled={saving}>{saving ? "Saving..." : editingId ? "Update Lot" : "Save Lot"}</button>
              {editingId && <button type="button" className="btn" onClick={resetForm}>Cancel</button>}
            </div>
          </form>
        </div>
      )}

      <div className="card">
        <div className="filters">
          <div className="field"><label>Search Name</label><input value={fName} onChange={(e) => { setFName(e.target.value); setPage(0); }} /></div>
          <div className="field"><label>Category</label>
            <select value={fCategory} onChange={(e) => { setFCategory(e.target.value); setPage(0); }}>
              <option value="">All</option>{categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
          </div>
          <div className="field"><label>Vendor</label>
            <select value={fVendor} onChange={(e) => { setFVendor(e.target.value); setPage(0); }}>
              <option value="">All</option>{vendors.map((v) => <option key={v.id} value={v.id}>{v.name}</option>)}
            </select>
          </div>
          <div className="field"><label>Year</label><input type="number" style={{ width: 90 }} value={fYear} onChange={(e) => { setFYear(e.target.value); setPage(0); }} /></div>
          <div className="field"><label>Rack</label><input style={{ width: 90 }} value={fRack} onChange={(e) => { setFRack(e.target.value); setPage(0); }} /></div>
          <label style={{ display: "flex", alignItems: "center", gap: 6, paddingBottom: 6 }}>
            <input type="checkbox" checked={fAvailable} onChange={(e) => { setFAvailable(e.target.checked); setPage(0); }} /> Available only
          </label>
        </div>

        {loading ? <div className="empty">Loading...</div> : !pageData || pageData.content.length === 0 ? <div className="empty">No stock lots match your filters.</div> : (
          <>
            <table>
              <thead>
                <tr><th>ID</th><th>Name</th><th>Category</th><th>Vendor</th><th>PO / Date</th><th>Rate</th><th>On Hand / Orig</th><th>Repair / WO / Ex</th><th>Rack</th>{canWrite && <th>Actions</th>}</tr>
              </thead>
              <tbody>
                {pageData.content.map((l) => (
                  <tr key={l.id}>
                    <td>{l.id}</td>
                    <td><strong>{l.name}</strong></td>
                    <td>{l.categoryName}</td>
                    <td>{l.vendorName}</td>
                    <td>{l.purchaseOrderNo}<br /><span style={{ color: "var(--muted)", fontSize: 12 }}>{l.purchaseDate}</span></td>
                    <td>{Number(l.rate).toFixed(2)}</td>
                    <td><span className={l.onHandQuantity > 0 ? "badge badge-green" : "badge badge-yellow"}>{l.onHandQuantity}</span> / {l.originalQuantity} {l.unitName}</td>
                    <td>{l.repairQuantity} / {l.writtenOffQuantity} / {l.exemptQuantity}</td>
                    <td>{l.rackNo ?? "-"}</td>
                    {canWrite && <td><button className="btn btn-sm" onClick={() => startEdit(l)}>Edit</button></td>}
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
