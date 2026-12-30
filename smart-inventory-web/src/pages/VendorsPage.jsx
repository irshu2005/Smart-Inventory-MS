import { useState } from "react";
import { api } from "../api";
import { PageHeader, Table, useFlash, useList } from "../ui";

const blank = { name: "", address: "", phoneNumber: "" };

export default function VendorsPage() {
  const { rows, reload } = useList("/api/vendors");
  const flash = useFlash();
  const [form, setForm] = useState(blank);
  const [selectedId, setSelectedId] = useState(null);
  const [busy, setBusy] = useState(false);

  function edit(row) {
    setSelectedId(row.id);
    setForm({ name: row.name || "", address: row.address || "", phoneNumber: row.phoneNumber || "" });
  }

  async function save() {
    setBusy(true);
    try {
      if (selectedId) {
        await api(`/api/vendors/${selectedId}`, { method: "PUT", body: form });
      } else {
        await api("/api/vendors", { method: "POST", body: form });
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
      await api(`/api/vendors/${selectedId}`, { method: "DELETE" });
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
      <PageHeader kicker="Initial records" title="Vendors">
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
            Phone
            <input
              value={form.phoneNumber}
              maxLength={10}
              onChange={(e) => setForm({ ...form, phoneNumber: e.target.value.replace(/\D/g, "") })}
            />
          </label>
          <label className="span-2">
            Address
            <textarea rows={3} value={form.address} onChange={(e) => setForm({ ...form, address: e.target.value })} />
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
          { key: "phoneNumber", header: "Phone" },
        ]}
      />
    </div>
  );
}
