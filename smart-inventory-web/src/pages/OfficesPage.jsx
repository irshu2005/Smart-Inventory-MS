import { useState } from "react";
import { api } from "../api";
import { PageHeader, Table, useFlash, useList } from "../ui";

const blank = { name: "", address: "", district: "", phoneNumber: "" };

export default function OfficesPage() {
  const { rows, reload } = useList("/api/branch-offices");
  const flash = useFlash();
  const [form, setForm] = useState(blank);
  const [selectedId, setSelectedId] = useState(null);
  const [busy, setBusy] = useState(false);

  function edit(row) {
    setSelectedId(row.id);
    setForm({
      name: row.name || "",
      address: row.address || "",
      district: row.district || "",
      phoneNumber: row.phoneNumber || "",
    });
  }

  async function save() {
    setBusy(true);
    try {
      if (selectedId) {
        await api(`/api/branch-offices/${selectedId}`, { method: "PUT", body: form });
      } else {
        await api("/api/branch-offices", { method: "POST", body: form });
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
      await api(`/api/branch-offices/${selectedId}`, { method: "DELETE" });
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
      <PageHeader kicker="Initial records" title="Branch offices">
        <button className="btn ghost" onClick={() => { setForm(blank); setSelectedId(null); }}>New</button>
        <button className="btn" disabled={busy} onClick={save}>Save</button>
        <button className="btn danger" disabled={!selectedId} onClick={remove}>Delete</button>
      </PageHeader>
      {flash.view}
      <div className="panel">
        <div className="form-grid">
          <label>
            Name
            <input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
          </label>
          <label>
            District
            <input value={form.district} onChange={(e) => setForm({ ...form, district: e.target.value })} />
          </label>
          <label>
            Phone
            <input value={form.phoneNumber} onChange={(e) => setForm({ ...form, phoneNumber: e.target.value })} />
          </label>
          <label>
            Address
            <input value={form.address} onChange={(e) => setForm({ ...form, address: e.target.value })} />
          </label>
        </div>
      </div>
      <Table
        selectedId={selectedId}
        onSelect={edit}
        rows={rows}
        columns={[
          { key: "id", header: "ID" },
          { key: "name", header: "Name" },
          { key: "address", header: "Address" },
          { key: "district", header: "District" },
          { key: "phoneNumber", header: "Phone" },
        ]}
      />
    </div>
  );
}
