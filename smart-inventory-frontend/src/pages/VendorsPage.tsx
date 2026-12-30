import { useCallback, useEffect, useState, type FormEvent } from "react";
import { vendorApi } from "../api/endpoints";
import type { PageResponse, Vendor } from "../api/types";
import { useAuth } from "../auth/AuthContext";
import { ErrorAlert } from "../components/ErrorAlert";
import { Pagination } from "../components/Pagination";

export function VendorsPage() {
  const { user } = useAuth();
  const isAdmin = user?.role === "ADMIN";
  const [pageData, setPageData] = useState<PageResponse<Vendor> | null>(null);
  const [page, setPage] = useState(0);
  const [activeFilter, setActiveFilter] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);

  const [editingId, setEditingId] = useState<number | null>(null);
  const [name, setName] = useState("");
  const [address, setAddress] = useState("");
  const [phone, setPhone] = useState("");
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    setLoading(true); setError(null);
    try {
      const active = activeFilter === "" ? undefined : activeFilter === "true";
      setPageData(await vendorApi.list({ page, size: 20, active }));
    } catch (e) { setError(e); } finally { setLoading(false); }
  }, [page, activeFilter]);

  useEffect(() => { void load(); }, [load]);

  function reset() { setEditingId(null); setName(""); setAddress(""); setPhone(""); }

  async function onSubmit(e: FormEvent) {
    e.preventDefault(); setError(null); setSaving(true);
    try {
      const body = { name: name.trim(), address: address.trim() || undefined, phone: phone.trim() || undefined };
      if (editingId) await vendorApi.update(editingId, body);
      else await vendorApi.create(body);
      reset(); await load();
    } catch (err) { setError(err); } finally { setSaving(false); }
  }

  async function toggle(v: Vendor) {
    setError(null);
    try { if (v.active) await vendorApi.deactivate(v.id); else await vendorApi.activate(v.id); await load(); }
    catch (err) { setError(err); }
  }

  return (
    <div>
      <div className="page-header"><h2>Vendors</h2></div>
      <ErrorAlert error={error} />
      {isAdmin && (
        <div className="card">
          <h3>{editingId ? "Edit Vendor" : "Create Vendor"}</h3>
          <form onSubmit={(e) => void onSubmit(e)}>
            <div className="form-grid" style={{ marginBottom: 12 }}>
              <div className="field"><label>Name *</label><input value={name} onChange={(e) => setName(e.target.value)} maxLength={150} required /></div>
              <div className="field"><label>Address</label><input value={address} onChange={(e) => setAddress(e.target.value)} maxLength={500} /></div>
              <div className="field"><label>Phone</label><input value={phone} onChange={(e) => setPhone(e.target.value)} maxLength={32} /></div>
            </div>
            <div className="actions">
              <button className="btn btn-primary" disabled={saving}>{saving ? "Saving..." : editingId ? "Update" : "Create"}</button>
              {editingId && <button type="button" className="btn" onClick={reset}>Cancel</button>}
            </div>
          </form>
        </div>
      )}
      <div className="card">
        <div className="filters">
          <div className="field"><label>Status</label>
            <select value={activeFilter} onChange={(e) => { setActiveFilter(e.target.value); setPage(0); }}>
              <option value="">All</option><option value="true">Active</option><option value="false">Inactive</option>
            </select>
          </div>
        </div>
        {loading ? <div className="empty">Loading...</div> : !pageData || pageData.content.length === 0 ? <div className="empty">No vendors found.</div> : (
          <>
            <table>
              <thead><tr><th>Name</th><th>Address</th><th>Phone</th><th>Status</th>{isAdmin && <th>Actions</th>}</tr></thead>
              <tbody>
                {pageData.content.map((v) => (
                  <tr key={v.id}>
                    <td>{v.name}</td><td>{v.address ?? "-"}</td><td>{v.phone ?? "-"}</td>
                    <td><span className={v.active ? "badge badge-green" : "badge badge-red"}>{v.active ? "Active" : "Inactive"}</span></td>
                    {isAdmin && (
                      <td className="actions">
                        {v.active && <button className="btn btn-sm" onClick={() => { setEditingId(v.id); setName(v.name); setAddress(v.address ?? ""); setPhone(v.phone ?? ""); }}>Edit</button>}
                        <button className="btn btn-sm" onClick={() => void toggle(v)}>{v.active ? "Deactivate" : "Activate"}</button>
                      </td>
                    )}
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
