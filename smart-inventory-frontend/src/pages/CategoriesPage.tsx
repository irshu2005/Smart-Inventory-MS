import { useCallback, useEffect, useState, type FormEvent } from "react";
import { categoryApi } from "../api/endpoints";
import type { Category, PageResponse } from "../api/types";
import { useAuth } from "../auth/AuthContext";
import { ErrorAlert } from "../components/ErrorAlert";
import { Pagination } from "../components/Pagination";

export function CategoriesPage() {
  const { user } = useAuth();
  const isAdmin = user?.role === "ADMIN";
  const [pageData, setPageData] = useState<PageResponse<Category> | null>(null);
  const [page, setPage] = useState(0);
  const [activeFilter, setActiveFilter] = useState<string>("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);

  const [editingId, setEditingId] = useState<number | null>(null);
  const [name, setName] = useState("");
  const [returnable, setReturnable] = useState(true);
  const [attributes, setAttributes] = useState<string[]>([""]);
  const [threshold, setThreshold] = useState("0");
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const active = activeFilter === "" ? undefined : activeFilter === "true";
      setPageData(await categoryApi.list({ page, size: 20, active }));
    } catch (e) { setError(e); } finally { setLoading(false); }
  }, [page, activeFilter]);

  useEffect(() => { void load(); }, [load]);

  function resetForm() {
    setEditingId(null); setName(""); setReturnable(true); setAttributes([""]); setThreshold("0");
  }

  function startEdit(c: Category) {
    setEditingId(c.id); setName(c.name); setReturnable(c.returnable);
    setAttributes(c.attributes.length > 0 ? [...c.attributes] : [""]); setThreshold(String(c.lowStockThreshold ?? 0));
  }

  function moveAttr(idx: number, dir: -1 | 1) {
    const next = [...attributes];
    const target = idx + dir;
    if (target < 0 || target >= next.length) return;
    [next[idx], next[target]] = [next[target], next[idx]];
    setAttributes(next);
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    const cleaned = attributes.map((a) => a.trim());
    if (!name.trim() || cleaned.length < 1 || cleaned.length > 10 || cleaned.some((a) => !a)) {
      setError(new Error("Name is required and 1 to 10 non-blank ordered attribute labels are required."));
      return;
    }
    setSaving(true);
    try {
          const parsedThreshold = Number(threshold);
    if (!Number.isInteger(parsedThreshold) || parsedThreshold < 0) {
      setError(new Error("Low stock threshold must be a whole number of 0 or more."));
      return;
    }
    const payload = { name: name.trim(), returnable, attributes: cleaned, lowStockThreshold: parsedThreshold };
      if (editingId) await categoryApi.update(editingId, payload);
      else await categoryApi.create(payload);
      resetForm();
      await load();
    } catch (err) { setError(err); } finally { setSaving(false); }
  }

  async function toggleActive(c: Category) {
    setError(null);
    try {
      if (c.active) await categoryApi.deactivate(c.id);
      else await categoryApi.activate(c.id);
      await load();
    } catch (err) { setError(err); }
  }

  return (
    <div>
      <div className="page-header"><h2>Categories</h2></div>
      <ErrorAlert error={error} />

      {isAdmin && (
        <div className="card">
          <h3>{editingId ? "Edit Category" : "Create Category"}</h3>
          <form onSubmit={(e) => void onSubmit(e)}>
            <div className="form-grid" style={{ marginBottom: 12 }}>
              <div className="field">
                <label>Name *</label>
                <input value={name} onChange={(e) => setName(e.target.value)} maxLength={150} required />
              </div>
              <div className="field">
                <label>Returnable *</label>
                <select value={String(returnable)} onChange={(e) => setReturnable(e.target.value === "true")}>
                  <option value="true">Yes (Returnable)</option>
                  <option value="false">No (Non-returnable)</option>
                </select>
              </div>
              <div className="field">
                <label>Low Stock Threshold</label>
                <input type="number" min="0" step="1" value={threshold} onChange={(e) => setThreshold(e.target.value)} />
              </div>
            </div>
            <div className="field" style={{ marginBottom: 12 }}>
              <label>Ordered Specification Labels (1 to 10, contiguous)</label>
              {attributes.map((attr, idx) => (
                <div key={idx} className="actions" style={{ marginBottom: 6 }}>
                  <span style={{ width: 24, color: "var(--muted)" }}>#{idx + 1}</span>
                  <input
                    style={{ flex: 1, minWidth: 180 }}
                    value={attr}
                    maxLength={120}
                    placeholder="Attribute label"
                    onChange={(e) => { const n = [...attributes]; n[idx] = e.target.value; setAttributes(n); }}
                    required
                  />
                  <button type="button" className="btn btn-sm" disabled={idx === 0} onClick={() => moveAttr(idx, -1)}>Up</button>
                  <button type="button" className="btn btn-sm" disabled={idx === attributes.length - 1} onClick={() => moveAttr(idx, 1)}>Down</button>
                  <button type="button" className="btn btn-sm" disabled={attributes.length <= 1} onClick={() => setAttributes(attributes.filter((_, i) => i !== idx))}>Remove</button>
                </div>
              ))}
              <div>
                <button type="button" className="btn btn-sm" disabled={attributes.length >= 10} onClick={() => setAttributes([...attributes, ""])}>
                  + Add Label
                </button>
              </div>
            </div>
            <div className="actions">
              <button className="btn btn-primary" disabled={saving}>{saving ? "Saving..." : editingId ? "Update" : "Create"}</button>
              {editingId && <button type="button" className="btn" onClick={resetForm}>Cancel</button>}
            </div>
          </form>
        </div>
      )}

      <div className="card">
        <div className="filters">
          <div className="field">
            <label>Status</label>
            <select value={activeFilter} onChange={(e) => { setActiveFilter(e.target.value); setPage(0); }}>
              <option value="">All</option><option value="true">Active</option><option value="false">Inactive</option>
            </select>
          </div>
        </div>
        {loading ? <div className="empty">Loading...</div> : !pageData || pageData.content.length === 0 ? <div className="empty">No categories found.</div> : (
          <>
            <table>
              <thead><tr><th>Name</th><th>Returnable</th><th>Low Stock Threshold</th><th>Attributes</th><th>Status</th>{isAdmin && <th>Actions</th>}</tr></thead>
              <tbody>
                {pageData.content.map((c) => (
                  <tr key={c.id}>
                    <td>{c.name}</td>
                    <td>{c.returnable ? "Yes" : "No"}</td><td>{c.lowStockThreshold}</td>
                    <td>{c.attributes.join(", ")}</td>
                    <td><span className={c.active ? "badge badge-green" : "badge badge-red"}>{c.active ? "Active" : "Inactive"}</span></td>
                    {isAdmin && (
                      <td className="actions">
                        {c.active && <button className="btn btn-sm" onClick={() => startEdit(c)}>Edit</button>}
                        <button className="btn btn-sm" onClick={() => void toggleActive(c)}>{c.active ? "Deactivate" : "Activate"}</button>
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
