import { useState } from "react";
import { api } from "../api";
import { PageHeader, Table, useFlash, useList } from "../ui";

const today = () => new Date().toISOString().slice(0, 10);

export default function TransfersPage() {
  const categories = useList("/api/categories").rows;
  const vendors = useList("/api/vendors").rows;
  const offices = useList("/api/branch-offices").rows;
  const flash = useFlash();
  const [filters, setFilters] = useState({ name: "", categoryId: "", vendorId: "", fromDate: "", toDate: "" });
  const [stock, setStock] = useState([]);
  const [selected, setSelected] = useState(null);
  const [cart, setCart] = useState([]);
  const [branchOfficeId, setBranchOfficeId] = useState("");
  const [transferDate, setTransferDate] = useState(today());
  const [requestNumber, setRequestNumber] = useState("");
  const [busy, setBusy] = useState(false);

  async function search(event) {
    event?.preventDefault();
    const params = new URLSearchParams();
    Object.entries(filters).forEach(([key, value]) => {
      if (value) params.set(key === "name" ? "name" : key, value);
    });
    try {
      setStock(await api(`/api/stock?${params.toString()}`));
    } catch (err) {
      flash.error(err.message);
    }
  }

  function addToCart() {
    if (!selected) return;
    if (cart.some((line) => line.itemId === selected.id)) {
      flash.error("This item already selected");
      return;
    }
    setCart([...cart, { itemId: selected.id, name: selected.name, max: selected.quantity, quantity: 1, unitValue: selected.unitValue }]);
  }

  async function send() {
    const lines = cart.filter((line) => Number(line.quantity) > 0);
    if (!lines.length || !branchOfficeId || !transferDate) {
      flash.error("Please fill the required data");
      return;
    }
    if (!window.confirm("Are you sure to save?")) return;
    setBusy(true);
    try {
      await api("/api/transfers", {
        method: "POST",
        body: {
          transferDate,
          branchOfficeId: Number(branchOfficeId),
          requestNumber,
          lines: lines.map((line) => ({ itemId: line.itemId, quantity: Number(line.quantity) })),
        },
      });
      flash.ok("Saved successfully");
      setCart([]);
      setStock([]);
      setSelected(null);
      setRequestNumber("");
    } catch (err) {
      flash.error(err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div>
      <PageHeader kicker="Movement" title="Item transfer" />
      {flash.view}
      <form className="panel" onSubmit={search}>
        <div className="form-grid three">
          <label>Item name<input value={filters.name} onChange={(e) => setFilters({ ...filters, name: e.target.value })} /></label>
          <label>
            Category
            <select value={filters.categoryId} onChange={(e) => setFilters({ ...filters, categoryId: e.target.value })}>
              <option value="">All</option>
              {categories.map((c) => <option key={c.id} value={c.id}>{c.categoryName}</option>)}
            </select>
          </label>
          <label>
            Vendor
            <select value={filters.vendorId} onChange={(e) => setFilters({ ...filters, vendorId: e.target.value })}>
              <option value="">All</option>
              {vendors.map((v) => <option key={v.id} value={v.id}>{v.name}</option>)}
            </select>
          </label>
          <label>From<input type="date" value={filters.fromDate} onChange={(e) => setFilters({ ...filters, fromDate: e.target.value })} /></label>
          <label>To<input type="date" value={filters.toDate} onChange={(e) => setFilters({ ...filters, toDate: e.target.value })} /></label>
        </div>
        <div className="actions" style={{ marginTop: 12 }}>
          <button className="btn" type="submit">Search inventory</button>
        </div>
      </form>

      <Table
        rows={stock}
        selectedId={selected?.id}
        onSelect={setSelected}
        columns={[
          { key: "id", header: "ID" },
          { key: "name", header: "Name" },
          { key: "categoryName", header: "Category" },
          { key: "quantity", header: "Qty" },
          { key: "unitValue", header: "Unit" },
          { key: "rackNo", header: "Rack" },
        ]}
      />

      <div className="panel" style={{ marginTop: 16 }}>
        <div className="actions">
          <button className="btn ghost" type="button" onClick={addToCart}>Add item</button>
          <button className="btn ghost" type="button" onClick={() => setCart(cart.filter((line) => line.itemId !== selected?.id))}>Remove</button>
        </div>
        <div className="table-wrap" style={{ marginTop: 12 }}>
          <table>
            <thead>
              <tr><th>ID</th><th>Name</th><th>Qty</th><th>Unit</th></tr>
            </thead>
            <tbody>
              {cart.map((line) => (
                <tr key={line.itemId}>
                  <td>{line.itemId}</td>
                  <td>{line.name}</td>
                  <td>
                    <input
                      className="cart-qty"
                      type="number"
                      min="1"
                      max={line.max}
                      value={line.quantity}
                      onChange={(e) => {
                        const qty = Number(e.target.value);
                        if (qty > line.max) {
                          flash.error(`The maximum qty in stock is ${line.max}`);
                          return;
                        }
                        setCart(cart.map((item) => item.itemId === line.itemId ? { ...item, quantity: e.target.value } : item));
                      }}
                    />
                  </td>
                  <td>{line.unitValue}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <div className="form-grid three" style={{ marginTop: 16 }}>
          <label>
            Receiver office
            <select value={branchOfficeId} onChange={(e) => setBranchOfficeId(e.target.value)}>
              <option value="">Select</option>
              {offices.map((o) => <option key={o.id} value={o.id}>{o.name}</option>)}
            </select>
          </label>
          <label>Date<input type="date" value={transferDate} onChange={(e) => setTransferDate(e.target.value)} /></label>
          <label>Request number<input value={requestNumber} onChange={(e) => setRequestNumber(e.target.value)} /></label>
        </div>
        <div className="actions" style={{ marginTop: 12 }}>
          <button className="btn copper" disabled={busy} onClick={send}>Transfer</button>
        </div>
      </div>
    </div>
  );
}
