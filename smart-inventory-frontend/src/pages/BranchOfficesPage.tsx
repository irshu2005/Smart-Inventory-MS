import { useCallback, useEffect, useState, type FormEvent } from "react";
import { branchApi } from "../api/endpoints";
import type { BranchOffice, PageResponse } from "../api/types";
import { useAuth } from "../auth/AuthContext";
import { ErrorAlert } from "../components/ErrorAlert";
import { Pagination } from "../components/Pagination";

export function BranchOfficesPage() {
  const { user } = useAuth();
  const isAdmin = user?.role === "ADMIN";
  const [pageData, setPageData] = useState<PageResponse<BranchOffice> | null>(null);
  const [page, setPage] = useState(0);
  const [activeFilter, setActiveFilter] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);

  const [editingId, setEditingId] = useState<number | null>(null);
  const [name, setName] = useState("");
  const [address, setAddress] = useState("");
  const [district, setDistrict] = useState("");
  const [phone, setPhone] = useState("");
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    setLoading(true); setError(null);
    try {
      const active = activeFilter === "" ? undefined : activeFilter === "true";
      setPageData(await branchApi.list({ page, size: 20, active }));
    } catch (e) { setError(e); } finally { setLoading(false); }
  }, [page, activeFilter]);

  useEffect(() => { void load(); }, [load]);

  function reset() { setEditingId(null); setName(""); setAddress(""); setDistrict(""); setPhone(""); }

  async function onSubmit(e: FormEvent) {
    e.preventDefault(); setError(null); setSaving(true);
    try {
      const body = { name: name.trim(), address: address.trim() || undefined, district: district.trim() || undefined, phone: phone.trim() || undefined };
      if (editingId) await branchApi.update(editingId, body);
      else await branchApi.create(body);
      reset(); await load();
    } catch (err) { setError(err); } finally { setSaving(false); }
  }

  async function toggle(b: BranchOffice) {
    setError(null);
    try { if (b.active) await branchApi.deactivate(b.id); else await branchApi.activate(b.id); await load(); }
    catch (err) { setError(err); }
  }

  return (
    <div>
      <div className="page-header"><h2>Branch Offices</h2></div>
      <ErrorAlert error={error} />
      {isAdmin && (
        <div className="card">
          <h3>{editingId ? "Edit Branch Office" : "Create Branch Office"}</h3>
          <form onSubmit={(e) => void onSubmit(e)}>
            <div className="form-grid" style={{ marginBottom: 12 }}>
              <div className="field"><label>Name *</label><input value={name} onChange={(e) => setName(e.target.value)} maxLength={150} required /></div>
              <div className="field"><label>District</label><input value={district} onChange={(e) => setDistrict(e.target.value)} maxLength={120} /></div>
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
        {loading ? <div className="empty">Loading...</div> : !pageData || pageData.content.length === 0 ? <div className="empty">No branch offices found.</div> : (
          <>
            <table>
              <thead><tr><th>Name</th><th>District</th><th>Address</th><th>Phone</th><th>Status</th>{isAdmin && <th>Actions</th>}</tr></thead>
              <tbody>
                {pageData.content.map((b) => (
                  <tr key={b.id}>
                    <td>{b.name}</td><td>{b.district ?? "-"}</td><td>{b.address ?? "-"}</td><td>{b.phone ?? "-"}</td>
                    <td><span className={b.active ? "badge badge-green" : "badge badge-red"}>{b.active ? "Active" : "Inactive"}</span></td>
                    {isAdmin && (
                      <td className="actions">
                        {b.active && <button className="btn btn-sm" onClick={() => { setEditingId(b.id); setName(b.name); setDistrict(b.district ?? ""); setAddress(b.address ?? ""); setPhone(b.phone ?? ""); }}>Edit</button>}
                        <button className="btn btn-sm" onClick={() => void toggle(b)}>{b.active ? "Deactivate" : "Activate"}</button>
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
