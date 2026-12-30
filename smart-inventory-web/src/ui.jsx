import { useEffect, useState } from "react";
import { api } from "./api";

export function useFlash() {
  const [flash, setFlash] = useState(null);
  function show(type, text) {
    setFlash({ type, text });
  }
  return {
    flash,
    ok: (text) => show("ok", text),
    error: (text) => show("error", text),
    clear: () => setFlash(null),
    view: flash ? <div className={`flash ${flash.type}`}>{flash.text}</div> : null,
  };
}

export function PageHeader({ kicker, title, children }) {
  return (
    <div className="page-head">
      <div>
        <div className="page-kicker">{kicker}</div>
        <h1 className="page-title">{title}</h1>
      </div>
      <div className="actions">{children}</div>
    </div>
  );
}

export function SpecFields({ prefixLabels, values, onChange }) {
  const fields = [];
  for (let i = 1; i <= 10; i += 1) {
    const key = `specification${i}`;
    const label = prefixLabels ? prefixLabels[key] : `Specification ${i}`;
    if (prefixLabels && !label) {
      continue;
    }
    fields.push(
      <label key={key}>
        {label || `Specification ${i}`}
        <input
          value={values[key] || ""}
          onChange={(e) => onChange({ ...values, [key]: e.target.value })}
        />
      </label>
    );
  }
  return <>{fields}</>;
}

export function categorySpecLabels(category) {
  if (!category) {
    return null;
  }
  const labels = {};
  for (let i = 1; i <= 10; i += 1) {
    labels[`specification${i}`] = category[`specification${i}`];
  }
  return labels;
}

export function emptySpecs() {
  const values = {};
  for (let i = 1; i <= 10; i += 1) {
    values[`specification${i}`] = "";
  }
  return values;
}

export function Table({ columns, rows, selectedId, onSelect, idKey = "id" }) {
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            {columns.map((col) => (
              <th key={col.key}>{col.header}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.length === 0 && (
            <tr>
              <td colSpan={columns.length}>No records found</td>
            </tr>
          )}
          {rows.map((row) => (
            <tr
              key={row[idKey]}
              className={selectedId === row[idKey] ? "selected" : ""}
              onClick={() => onSelect?.(row)}
            >
              {columns.map((col) => (
                <td key={col.key}>{col.render ? col.render(row) : row[col.key]}</td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function useList(path) {
  const [rows, setRows] = useState([]);
  const [error, setError] = useState("");
  async function reload() {
    const data = await api(path);
    setRows(data);
    return data;
  }
  useEffect(() => {
    reload().catch((err) => setError(err.message));
  }, [path]);
  return { rows, setRows, error, setError, reload };
}
