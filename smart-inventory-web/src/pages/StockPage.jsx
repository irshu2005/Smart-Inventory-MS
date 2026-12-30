import { useMemo, useState } from "react";
import { api } from "../api";
import { PageHeader, SpecFields, Table, categorySpecLabels, emptySpecs, useFlash, useList } from "../ui";

export default function StockPage() {
  const categories = useList("/api/categories").rows;
  const vendors = useList("/api/vendors").rows;
  const flash = useFlash();
  const [filters, setFilters] = useState({
    name: "",
    categoryId: "",
    vendorId: "",
    rackNo: "",
    fromDate: "",
    toDate: "",
    ...emptySpecs(),
  });
  const [rows, setRows] = useState([]);

  const selectedCategory = useMemo(
    () => categories.find((c) => String(c.id) === String(filters.categoryId)),
    [categories, filters.categoryId]
  );

  async function search(event) {
    event?.preventDefault();
    const params = new URLSearchParams();
    Object.entries({
      name: filters.name,
      categoryId: filters.categoryId,
      vendorId: filters.vendorId,
      rackNo: filters.rackNo,
      fromDate: filters.fromDate,
      toDate: filters.toDate,
      spec1: filters.specification1,
      spec2: filters.specification2,
      spec3: filters.specification3,
      spec4: filters.specification4,
      spec5: filters.specification5,
      spec6: filters.specification6,
      spec7: filters.specification7,
      spec8: filters.specification8,
      spec9: filters.specification9,
      spec10: filters.specification10,
    }).forEach(([key, value]) => {
      if (value) params.set(key, value);
    });
    try {
      const data = await api(`/api/stock?${params.toString()}`);
      setRows(data);
      if (data.length === 0) flash.error("No records found");
    } catch (err) {
      flash.error(err.message);
    }
  }

  return (
    <div>
      <PageHeader kicker="Search" title="Stock query" />
      {flash.view}
      <form className="panel" onSubmit={search}>
        <div className="form-grid three">
          <label>
            Item name
            <input value={filters.name} onChange={(e) => setFilters({ ...filters, name: e.target.value })} />
          </label>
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
          <label>
            Rack number
            <input value={filters.rackNo} onChange={(e) => setFilters({ ...filters, rackNo: e.target.value })} />
          </label>
          <label>
            From
            <input type="date" value={filters.fromDate} onChange={(e) => setFilters({ ...filters, fromDate: e.target.value })} />
          </label>
          <label>
            To
            <input type="date" value={filters.toDate} onChange={(e) => setFilters({ ...filters, toDate: e.target.value })} />
          </label>
        </div>
        {selectedCategory && (
          <div className="form-grid" style={{ marginTop: 12 }}>
            <SpecFields prefixLabels={categorySpecLabels(selectedCategory)} values={filters} onChange={setFilters} />
          </div>
        )}
        <div className="actions" style={{ marginTop: 16 }}>
          <button className="btn copper" type="submit">Search</button>
          <button className="btn ghost" type="button" onClick={() => { setFilters({ name: "", categoryId: "", vendorId: "", rackNo: "", fromDate: "", toDate: "", ...emptySpecs() }); setRows([]); }}>Reset</button>
        </div>
      </form>
      <Table
        rows={rows}
        columns={[
          { key: "id", header: "ID" },
          { key: "name", header: "Name" },
          { key: "categoryName", header: "Category" },
          { key: "specificationText", header: "Specification" },
          { key: "addedTypeLabel", header: "Added type" },
          { key: "quantity", header: "Remaining qty" },
          { key: "unitValue", header: "Unit" },
          { key: "rate", header: "Rate" },
          { key: "vendorName", header: "Vendor" },
        ]}
      />
    </div>
  );
}
