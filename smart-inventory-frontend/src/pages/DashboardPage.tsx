import { useEffect, useState } from "react";
import { reportApi } from "../api/endpoints";
import type { DashboardData } from "../api/types";
import { ErrorAlert } from "../components/ErrorAlert";

export function DashboardPage() {
  const [data, setData] = useState<DashboardData | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    reportApi.dashboard().then(setData).catch(setError).finally(() => setLoading(false));
  }, []);

  if (loading) return <div className="empty">Loading dashboard...</div>;

  return (
    <div>
      <div className="page-header"><h2>Dashboard</h2></div>
      <ErrorAlert error={error} />
      {data && (
        <>
          <div className="kpi-grid">
            <div className="kpi"><div className="label">Active Stock Lots</div><div className="value">{data.activeStockLots}</div></div>
            <div className="kpi"><div className="label">Total On-Hand Qty</div><div className="value">{data.totalOnHandQuantity}</div></div>
            <div className="kpi"><div className="label">On-Hand Value</div><div className="value">{Number(data.totalOnHandValue).toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })}</div></div>
            <div className="kpi"><div className="label">Open Transfer Lines</div><div className="value">{data.openTransferLines}</div></div>
            <div className="kpi"><div className="label">In Repair</div><div className="value">{data.totalRepairQuantity}</div></div>
            <div className="kpi"><div className="label">Written Off</div><div className="value">{data.totalWrittenOffQuantity}</div></div>
            <div className="kpi"><div className="label">Exempt</div><div className="value">{data.totalExemptQuantity}</div></div>
            <div className="kpi"><div className="label">Transfers / Returns</div><div className="value">{data.totalTransfers} / {data.totalReturns}</div></div>
          </div>

          <div className="card">
            <h3>Low Stock Alerts</h3>
            {data.lowStockItems.length === 0 ? (
              <div className="empty">No active lots are at or below their threshold.</div>
            ) : (
              <table>
                <thead><tr><th>Lot</th><th>Category</th><th>On Hand</th><th>Threshold</th><th>Unit</th></tr></thead>
                <tbody>
                  {data.lowStockItems.map((i) => (
                    <tr key={i.stockLotId}>
                      <td>{i.name}</td><td>{i.categoryName}</td>
                      <td><span className="badge badge-red">{i.onHandQuantity}</span></td>
                      <td>{i.threshold}</td><td>{i.unitName}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>

          <div className="card">
            <h3>Recent Stock Movements</h3>
            {data.recentMovements.length === 0 ? (
              <div className="empty">No stock movements recorded yet.</div>
            ) : (
              <table>
                <thead><tr><th>When</th><th>Lot</th><th>Type</th><th>On-Hand Δ</th><th>Repair Δ</th><th>Write-Off Δ</th><th>Exempt Δ</th><th>By</th><th>Note</th></tr></thead>
                <tbody>
                  {data.recentMovements.map((m) => (
                    <tr key={m.id}>
                      <td>{m.createdAt.replace("T", " ").slice(0, 19)}</td>
                      <td>{m.stockLotName}</td>
                      <td><span className="badge badge-blue">{m.movementType}</span></td>
                      <td>{m.quantityDelta}</td><td>{m.repairDelta}</td><td>{m.writtenOffDelta}</td><td>{m.exemptDelta}</td>
                      <td>{m.createdByUsername ?? "-"}</td><td>{m.note ?? ""}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        </>
      )}
    </div>
  );
}
