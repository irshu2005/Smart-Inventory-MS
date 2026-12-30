import { useState } from "react";
import { api } from "../api";
import { PageHeader, Table, useFlash, useList } from "../ui";

export default function UnitsPage() {
  const { rows, reload } = useList("/api/units");
  const flash = useFlash();
  const [value, setValue] = useState("");
  const [selectedId, setSelectedId] = useState(null);
  const [busy, setBusy] = useState(false);

  async function save() {
    setBusy(true);
    try {
      const body = { value };
      if (selectedId) {
        await api(`/api/units/${selectedId}`, { method: "PUT", body });
      } else {
        await api("/api/units", { method: "POST", body });
      }
      flash.ok("Saved successfully");
      setValue("");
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
      await api(`/api/units/${selectedId}`, { method: "DELETE" });
      flash.ok("Deleted");
      setValue("");
      setSelectedId(null);
      await reload();
    } catch (err) {
      flash.error(err.message);
    }
  }

  return (
    <div>
      <PageHeader kicker="Initial records" title="Unit types">
        <button className="btn ghost" onClick={() => { setValue(""); setSelectedId(null); }}>New</button>
        <button className="btn" disabled={busy} onClick={save}>Save</button>
        <button className="btn danger" disabled={!selectedId} onClick={remove}>Delete</button>
      </PageHeader>
      {flash.view}
      <div className="panel">
        <label style={{ maxWidth: 360 }}>
          Name
          <input value={value} onChange={(e) => setValue(e.target.value)} />
        </label>
      </div>
      <Table
        selectedId={selectedId}
        onSelect={(row) => { setSelectedId(row.id); setValue(row.value || ""); }}
        rows={rows}
        columns={[
          { key: "id", header: "ID" },
          { key: "value", header: "Name" },
          { key: "lastModifiedDate", header: "Updated", render: (row) => row.lastModifiedDate ? String(row.lastModifiedDate).slice(0, 10) : "" },
        ]}
      />
    </div>
  );
}
