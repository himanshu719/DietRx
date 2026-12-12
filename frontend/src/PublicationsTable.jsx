import { useEffect, useState } from "react";
import { EntityLink, Source } from "./RelationTable";

/** Direct food-disease evidence. `load()` must return Evidence[]. */
export default function PublicationsTable({ load }) {
  const [rows, setRows] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    let stale = false;
    load().then((r) => { if (!stale) setRows(r); }).catch((e) => { if (!stale) setError(e.message); });
    return () => { stale = true; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  if (error) return <p className="error" role="alert">{error}</p>;
  if (!rows) return <p className="status">Loading…</p>;
  if (rows.length === 0) return <p className="empty">No paper-based evidence is in the data yet.</p>;

  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr><th>Food</th><th>Disease</th><th>Finding</th><th>Source</th><th>Sentence</th></tr>
        </thead>
        <tbody>
          {rows.map((r, i) => (
            <tr key={i}>
              <td><EntityLink e={r.food} /></td>
              <td><EntityLink e={r.disease} /></td>
              <td>{r.association}</td>
              <td className="sources">
                {r.pmid ? <Source id={r.pmid} /> : <span>{r.source}</span>}
                {r.title && <div className="muted">{r.title}{r.journal ? `, ${r.journal}` : ""}{r.year ? ` (${r.year})` : ""}</div>}
              </td>
              <td className="muted">{r.sentence ?? "—"}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
