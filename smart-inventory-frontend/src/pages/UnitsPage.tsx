import { useCallback, useEffect, useState, type FormEvent } from "react";
import { unitApi } from "../api/endpoints";
import type { PageResponse, Unit } from "../api/types";
import { useAuth } from "../auth/AuthContext";
import { ErrorAlert } from "../components/ErrorAlert";
import { Pagination } from "../components/Pagination";

export function UnitsPage() {
  const { user } = useAuth();
  const isAdmin = user?.role === "ADMIN";
  const [pageData, setPageData] = useState<PageResponse<Unit> | null>(null);
  const [page, setPage] = useState(0);
  const [activeFilter, setActiveFilter] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [name, setName] = useState("");
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    setLoading(true); setError(null);
    try {
      const active = activeFilter === "" ? undefined : activeFilter === "true";
      setPageData(await unitApi.list({ page, size: 20, active }));
    } catch (e) { setError(e); } finally { setLoading(false); }
  }, [page, activeFilter]);

  useEffect(() => { void load(); }, [load]);

  async function onSubmit(e: FormEvent) {
    e.preventDefault(); setError(null); setSaving(true);
    try {
      if (editingId) await unitApi.update(editingId, { name: name.trim() });
      else await unitApi.create({ name: name.trim() });
      setEditingId(null); setName(""); await load();
    } catch (err) { setError(err); } finally { setSaving(false); }
  }

  async function toggle(u: Unit) {
    setError(null);
    try { if (u.active) await unitApi.deactivate(u.id); else await unitApi.activate(u.id); await load(); }
    catch (err) { setError(err); }
  }

  return (
    <div>
      <div className="page-header"><h2>Units</h2></div>
      <ErrorAlert error={error} />
      {isAdmin && (
        <div className="card">
          <h3>{editingId ? "Edit Unit" : "Create Unit"}</h3>
          <form onSubmit={(e) => void onSubmit(e)} className="filters">
            <div className="field"><label>Name *</label><input value={name} onChange={(e) => setName(e.target.value)} maxLength={150} required /></div>
            <button className="btn btn-primary" disabled={saving}>{saving ? "Saving..." : editingId ? "Update" : "Create"}</button>
            {editingId && <button type="button" className="btn" onClick={() => { setEditingId(null); setName(""); }}>Cancel</button>}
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
        {loading ? <div className="empty">Loading...</div> : !pageData || pageData.content.length === 0 ? <div className="empty">No units found.</div> : (
          <>
            <table>
              <thead><tr><th>Name</th><th>Status</th>{isAdmin && <th>Actions</th>}</tr></thead>
              <tbody>
                {pageData.content.map((u) => (
                  <tr key={u.id}>
                    <td>{u.name}</td>
                    <td><span className={u.active ? "badge badge-green" : "badge badge-red"}>{u.active ? "Active" : "Inactive"}</span></td>
                    {isAdmin && (
                      <td className="actions">
                        {u.active && <button className="btn btn-sm" onClick={() => { setEditingId(u.id); setName(u.name); }}>Edit</button>}
                        <button className="btn btn-sm" onClick={() => void toggle(u)}>{u.active ? "Deactivate" : "Activate"}</button>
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
