import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { TYPES, entityUrl } from "./types";

export function Source({ id }) {
  return /^\d+$/.test(id) ? (
    <a href={`https://pubmed.ncbi.nlm.nih.gov/${id}/`} target="_blank" rel="noreferrer">PMID {id}</a>
  ) : (
    <span>{id}</span>
  );
}

export function EntityLink({ e }) {
  return (
    <Link to={entityUrl(e.type, e.name)} className="entity-link">
      <span className="dot" style={{ background: TYPES[e.type].color }} />
      {e.name}
    </Link>
  );
}

function downloadCsv(filename, rows) {
  const esc = (v) => `"${String(v ?? "").replaceAll('"', '""')}"`;
  const lines = [["from", "relation", "to", "evidence", "sources"].map(esc).join(",")];
  rows.forEach((r) =>
    lines.push([r.from.name, r.relation, r.to.name, r.evidenceType, r.sources.join("; ")].map(esc).join(","))
  );
  const url = URL.createObjectURL(new Blob([lines.join("\n")], { type: "text/csv" }));
  const a = Object.assign(document.createElement("a"), { href: url, download: `${filename}.csv` });
  a.click();
  URL.revokeObjectURL(url);
}

/** Paged table of Relation rows. `load(page)` must return a PageResponse<Relation>. */
export default function RelationTable({ load, emptyText, filename }) {
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    let stale = false;
    setData(null); setError(null);
    load(page)
      .then((d) => { if (!stale) setData(d); })
      .catch((e) => { if (!stale) setError(e.message); });
    return () => { stale = true; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [page]);

  if (error) return <p className="error" role="alert">{error}</p>;
  if (!data) return <p className="status">Loading…</p>;
  if (data.items.length === 0) return <p className="empty">{emptyText}</p>;

  const pages = Math.max(1, Math.ceil(data.total / data.size));
  return (
    <>
      <div className="table-wrap">
        <table>
          <thead>
            <tr><th>From</th><th>Relation</th><th>To</th><th>Evidence</th><th>Sources</th></tr>
          </thead>
          <tbody>
            {data.items.map((r, i) => (
              <tr key={i}>
                <td><EntityLink e={r.from} /></td>
                <td>{r.relation}</td>
                <td><EntityLink e={r.to} /></td>
                <td><span className={`ev ev-${r.evidenceType}`}>{r.evidenceType}</span></td>
                <td className="sources">{r.sources.map((s) => <Source key={s} id={s} />)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <div className="pager">
        <button disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
        <span>Page {page + 1} of {pages} · {data.total} links</span>
        <button disabled={page + 1 >= pages} onClick={() => setPage(page + 1)}>Next</button>
        <button className="ghost" onClick={() => downloadCsv(filename, data.items)}>Download this page as CSV</button>
      </div>
    </>
  );
}
