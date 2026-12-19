import { useState } from "react";
import { api } from "../api";
import { PageHeader, SpecFields, Table, emptySpecs, useFlash, useList } from "../ui";

const blank = {
  categoryName: "",
  categoryType: 1,
  ...emptySpecs(),
};

export default function CategoriesPage() {
  const { rows, reload } = useList("/api/categories");
  const flash = useFlash();
  const [form, setForm] = useState(blank);
  const [selectedId, setSelectedId] = useState(null);
  const [busy, setBusy] = useState(false);

  function edit(row) {
    setSelectedId(row.id);
    setForm({ ...blank, ...row, categoryType: row.categoryType || 1 });
  }

  async function save(isNew) {
    setBusy(true);
    try {
      const payload = { ...form, categoryType: Number(form.categoryType) };
      if (isNew) {
        await api("/api/categories", { method: "POST", body: payload });
      } else {
        await api(`/api/categories/${selectedId}`, { method: "PUT", body: payload });
      }
      flash.ok("Saved successfully");
      setForm(blank);
      setSelectedId(null);
      await reload();
    } catch (err) {
      flash.error(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function remove() {
    if (!selectedId || !window.confirm("Are you sure to delete?")) return;
    try {
      await api(`/api/categories/${selectedId}`, { method: "DELETE" });
      flash.ok("Deleted");
      setForm(blank);
      setSelectedId(null);
      await reload();
    } catch (err) {
      flash.error(err.message);
    }
  }

  return (
    <div>
      <PageHeader kicker="Initial records" title="Categories">
        <button className="btn ghost" onClick={() => { setForm(blank); setSelectedId(null); }}>New</button>
        <button className="btn" disabled={busy} onClick={() => save(!selectedId)}>Save</button>
        <button className="btn danger" disabled={!selectedId} onClick={remove}>Delete</button>
      </PageHeader>
      {flash.view}
      <div className="panel">
        <div className="form-grid">
          <label>
            Name
            <input value={form.categoryName} onChange={(e) => setForm({ ...form, categoryName: e.target.value })} />
          </label>
          <label>
            Type
            <select value={form.categoryType} onChange={(e) => setForm({ ...form, categoryType: e.target.value })}>
              <option value={1}>Returnable</option>
              <option value={2}>Non-returnable</option>
            </select>
          </label>
          <SpecFields values={form} onChange={setForm} />
        </div>
      </div>
      <Table
        selectedId={selectedId}
        onSelect={edit}
        rows={rows}
        columns={[
          { key: "id", header: "ID" },
          { key: "categoryName", header: "Name" },
          { key: "categoryTypeLabel", header: "Type" },
          { key: "specification1", header: "Spec 1" },
        ]}
      />
    </div>
  );
}
