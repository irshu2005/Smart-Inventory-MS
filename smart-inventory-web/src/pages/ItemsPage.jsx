import { useMemo, useState } from "react";
import { api } from "../api";
import { PageHeader, SpecFields, Table, categorySpecLabels, emptySpecs, useFlash, useList } from "../ui";

const today = () => new Date().toISOString().slice(0, 10);

function blankItem() {
  return {
    purchaseOrderNo: "",
    name: "",
    categoryId: "",
    vendorId: "",
    unitId: "",
    partsNumber: "",
    serialNumber: "",
    rackNo: "",
    quantity: 1,
    rate: 0,
    purchaseDate: today(),
    ...emptySpecs(),
  };
}

export default function ItemsPage() {
  const { rows, reload } = useList("/api/items");
  const categories = useList("/api/categories").rows;
  const vendors = useList("/api/vendors").rows;
  const units = useList("/api/units").rows;
  const flash = useFlash();
  const [form, setForm] = useState(blankItem());
  const [selectedId, setSelectedId] = useState(null);
  const [busy, setBusy] = useState(false);

  const selectedCategory = useMemo(
    () => categories.find((c) => String(c.id) === String(form.categoryId)),
    [categories, form.categoryId]
  );

  function edit(row) {
    setSelectedId(row.id);
    setForm({
      ...blankItem(),
      ...row,
      categoryId: row.categoryId || "",
      vendorId: row.vendorId || "",
      unitId: row.unitId || "",
      purchaseDate: row.purchaseDate ? String(row.purchaseDate).slice(0, 10) : today(),
    });
  }

  async function save() {
    setBusy(true);
    try {
      const payload = {
        ...form,
        categoryId: Number(form.categoryId),
        vendorId: Number(form.vendorId),
        unitId: form.unitId ? Number(form.unitId) : null,
        quantity: Number(form.quantity),
        rate: Number(form.rate),
      };
      if (selectedId) {
        await api(`/api/items/${selectedId}`, { method: "PUT", body: payload });
      } else {
        await api("/api/items", { method: "POST", body: payload });
      }
      flash.ok("Saved successfully");
      setForm(blankItem());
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
      await api(`/api/items/${selectedId}`, { method: "DELETE" });
      flash.ok("Deleted");
      setForm(blankItem());
      setSelectedId(null);
      await reload();
    } catch (err) {
      flash.error(err.message);
    }
  }

  const total = (Number(form.rate) || 0) * (Number(form.quantity) || 0);

  return (
    <div>
      <PageHeader kicker="Entry" title="Item entry">
        <button className="btn ghost" onClick={() => { setForm(blankItem()); setSelectedId(null); }}>New</button>
        <button className="btn" disabled={busy} onClick={save}>Save</button>
        <button className="btn danger" disabled={!selectedId} onClick={remove}>Delete</button>
      </PageHeader>
      {flash.view}
      <div className="panel">
        <div className="form-grid three">
          <label>
            Purchase order no.
            <input value={form.purchaseOrderNo} onChange={(e) => setForm({ ...form, purchaseOrderNo: e.target.value })} />
          </label>
          <label>
            Name
            <input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
          </label>
          <label>
            Category
            <select value={form.categoryId} onChange={(e) => setForm({ ...form, categoryId: e.target.value })}>
              <option value="">Select</option>
              {categories.map((c) => <option key={c.id} value={c.id}>{c.categoryName}</option>)}
            </select>
          </label>
          <label>
            Vendor
            <select value={form.vendorId} onChange={(e) => setForm({ ...form, vendorId: e.target.value })}>
              <option value="">Select</option>
              {vendors.map((v) => <option key={v.id} value={v.id}>{v.name}</option>)}
            </select>
          </label>
          <label>
            Unit
            <select value={form.unitId} onChange={(e) => setForm({ ...form, unitId: e.target.value })}>
              <option value="">Select</option>
              {units.map((u) => <option key={u.id} value={u.id}>{u.value}</option>)}
            </select>
          </label>
          <label>
            Quantity
            <input type="number" min="1" value={form.quantity} onChange={(e) => setForm({ ...form, quantity: e.target.value })} />
          </label>
          <label>
            Rate
            <input type="number" min="0" step="0.01" value={form.rate} onChange={(e) => setForm({ ...form, rate: e.target.value })} />
          </label>
          <label>
            Total
            <input value={total} readOnly />
          </label>
          <label>
            Purchase date
            <input type="date" value={form.purchaseDate} onChange={(e) => setForm({ ...form, purchaseDate: e.target.value })} />
          </label>
          <label>
            Parts number
            <input value={form.partsNumber} onChange={(e) => setForm({ ...form, partsNumber: e.target.value })} />
          </label>
          <label>
            Serial number
            <input value={form.serialNumber} onChange={(e) => setForm({ ...form, serialNumber: e.target.value })} />
          </label>
          <label>
            Rack number
            <input value={form.rackNo} onChange={(e) => setForm({ ...form, rackNo: e.target.value })} />
          </label>
        </div>
        {selectedCategory && (
          <div className="form-grid" style={{ marginTop: 16 }}>
            <SpecFields prefixLabels={categorySpecLabels(selectedCategory)} values={form} onChange={setForm} />
          </div>
        )}
      </div>
      <Table
        selectedId={selectedId}
        onSelect={edit}
        rows={rows}
        columns={[
          { key: "id", header: "ID" },
          { key: "name", header: "Name" },
          { key: "categoryName", header: "Category" },
          { key: "specificationText", header: "Specification" },
          { key: "quantity", header: "Qty in stock" },
          { key: "originalQuantity", header: "Original qty" },
          { key: "rate", header: "Rate" },
          { key: "vendorName", header: "Vendor" },
        ]}
      />
    </div>
  );
}
