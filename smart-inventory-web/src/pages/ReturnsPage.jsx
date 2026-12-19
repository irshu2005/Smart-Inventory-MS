import { useState } from "react";
import { api } from "../api";
import { PageHeader, Table, useFlash, useList } from "../ui";

const statuses = [
  { id: 1, label: "Good" },
  { id: 2, label: "Unrepairable" },
  { id: 3, label: "Needs Repair" },
  { id: 4, label: "Exemption" },
];

export default function ReturnsPage() {
  const categories = useList("/api/categories/returnable").rows;
  const offices = useList("/api/branch-offices").rows;
  const flash = useFlash();
  const [filters, setFilters] = useState({ itemName: "", categoryId: "", branchOfficeId: "", requestNumber: "", fromDate: "", toDate: "" });
  const [rows, setRows] = useState([]);
  const [selected, setSelected] = useState(null);
  const [cart, setCart] = useState([]);
  const [returnNumber, setReturnNumber] = useState("");
  const [busy, setBusy] = useState(false);

  async function search(event) {
    event?.preventDefault();
    const params = new URLSearchParams();
    Object.entries(filters).forEach(([key, value]) => { if (value) params.set(key, value); });
    try {
      const data = await api(`/api/transfers/open?${params.toString()}`);
      setRows(data);
      if (data.length === 0) flash.error("No records found");
    } catch (err) {
      flash.error(err.message);
    }
  }

  function addToCart() {
    if (!selected) return;
    if (cart.some((line) => line.transferId === selected.id)) {
      flash.error("This item already selected");
      return;
    }
    setCart([...cart, {
      transferId: selected.id,
      name: selected.itemName,
      max: selected.remainingQtyToReturn,
      quantity: 1,
      damageStatus: 1,
      unitValue: selected.unitValue,
    }]);
  }

  async function receive() {
    const lines = cart.filter((line) => Number(line.quantity) > 0 && Number(line.damageStatus) > 0);
    if (!lines.length) {
      flash.error("Please fill the required data");
      return;
    }
    if (!window.confirm("Are you sure to save?")) return;
    setBusy(true);
    try {
      await api("/api/returns", {
        method: "POST",
        body: {
          returnNumber,
          lines: lines.map((line) => ({
            transferId: line.transferId,
            quantity: Number(line.quantity),
            damageStatus: Number(line.damageStatus),
          })),
        },
      });
      flash.ok("Saved successfully");
      setCart([]);
      setRows([]);
      setReturnNumber("");
    } catch (err) {
      flash.error(err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div>
      <PageHeader kicker="Movement" title="Item return" />
      {flash.view}
      <form className="panel" onSubmit={search}>
        <div className="form-grid three">
          <label>Item name<input value={filters.itemName} onChange={(e) => setFilters({ ...filters, itemName: e.target.value })} /></label>
          <label>
            Category
            <select value={filters.categoryId} onChange={(e) => setFilters({ ...filters, categoryId: e.target.value })}>
              <option value="">All returnable</option>
              {categories.map((c) => <option key={c.id} value={c.id}>{c.categoryName}</option>)}
            </select>
          </label>
          <label>Request no.<input value={filters.requestNumber} onChange={(e) => setFilters({ ...filters, requestNumber: e.target.value })} /></label>
          <label>
            Receiver
            <select value={filters.branchOfficeId} onChange={(e) => setFilters({ ...filters, branchOfficeId: e.target.value })}>
              <option value="">All</option>
              {offices.map((o) => <option key={o.id} value={o.id}>{o.name}</option>)}
            </select>
          </label>
          <label>From<input type="date" value={filters.fromDate} onChange={(e) => setFilters({ ...filters, fromDate: e.target.value })} /></label>
          <label>To<input type="date" value={filters.toDate} onChange={(e) => setFilters({ ...filters, toDate: e.target.value })} /></label>
        </div>
        <div className="actions" style={{ marginTop: 12 }}>
          <button className="btn" type="submit">Search</button>
        </div>
      </form>

      <Table
        rows={rows}
        selectedId={selected?.id}
        onSelect={setSelected}
        columns={[
          { key: "id", header: "ID" },
          { key: "itemName", header: "Name" },
          { key: "categoryName", header: "Category" },
          { key: "branchOfficeName", header: "Sent to" },
          { key: "requestNumber", header: "Request no." },
          { key: "remainingQtyToReturn", header: "Remaining" },
        ]}
      />

      <div className="panel" style={{ marginTop: 16 }}>
        <div className="actions">
          <button className="btn ghost" onClick={addToCart}>Add item</button>
          <button className="btn ghost" onClick={() => setCart(cart.filter((line) => line.transferId !== selected?.id))}>Remove</button>
        </div>
        <div className="table-wrap" style={{ marginTop: 12 }}>
          <table>
            <thead>
              <tr><th>ID</th><th>Name</th><th>Goods status</th><th>Qty</th><th>Unit</th></tr>
            </thead>
            <tbody>
              {cart.map((line) => (
                <tr key={line.transferId}>
                  <td>{line.transferId}</td>
                  <td>{line.name}</td>
                  <td>
                    <select value={line.damageStatus} onChange={(e) => setCart(cart.map((item) => item.transferId === line.transferId ? { ...item, damageStatus: e.target.value } : item))}>
                      {statuses.map((status) => <option key={status.id} value={status.id}>{status.label}</option>)}
                    </select>
                  </td>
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
                          flash.error(`The maximum qty remaining to return is ${line.max}`);
                          return;
                        }
                        setCart(cart.map((item) => item.transferId === line.transferId ? { ...item, quantity: e.target.value } : item));
                      }}
                    />
                  </td>
                  <td>{line.unitValue}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <div className="form-grid" style={{ marginTop: 16 }}>
          <label>Return number<input value={returnNumber} onChange={(e) => setReturnNumber(e.target.value)} /></label>
        </div>
        <div className="actions" style={{ marginTop: 12 }}>
          <button className="btn copper" disabled={busy} onClick={receive}>Receive</button>
        </div>
      </div>
    </div>
  );
}
