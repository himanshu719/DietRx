import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { detail, related, publications } from "./api";
import { TYPES, typeFromPath } from "./types";
import RelationTable from "./RelationTable";
import PublicationsTable from "./PublicationsTable";
import GraphView from "./GraphView";
import EffectsView from "./EffectsView";

export default function EntityPage() {
  const { typePath, name } = useParams();
  const type = typeFromPath(typePath);

  const [info, setInfo] = useState(null);
  const [tab, setTab] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    setInfo(null); setTab(null); setError(null);
    if (!type) { setError(`Unknown type '${typePath}'.`); return; }
    detail(typePath, name)
      .then((d) => {
        setInfo(d);
        setTab(type === "FOOD" ? "EFFECTS" : (Object.keys(d.relatedCounts)[0] ?? "GRAPH"));
      })
      .catch((e) => setError(e.message));
  }, [typePath, name, type]);

  if (error) {
    return (
      <div>
        <p className="error" role="alert">{error}</p>
        <p><Link to="/">Back to search</Link></p>
      </div>
    );
  }
  if (!info) return <p className="status">Loading…</p>;

  const meta = TYPES[type];
  const hasPapers = type === "FOOD" || type === "DISEASE";
  const tabs = [
    ...(type === "FOOD" ? [{ key: "EFFECTS", label: "health effects" }] : []),
    ...Object.entries(info.relatedCounts).map(([t, n]) => ({ key: t, label: `${TYPES[t].plural} (${n})` })),
    ...(hasPapers ? [{ key: "PAPERS", label: "papers" }] : []),
    { key: "GRAPH", label: "graph" },
  ];

  return (
    <article>
      <header className="entity-head" style={{ "--c": meta.color }}>
        <span className="kind">{meta.label}</span>
        <h1>{info.entity.name}</h1>
        {info.description && <p>{info.description}</p>}
        {info.synonyms.length > 0 && <p className="muted">Also called: {info.synonyms.join(", ")}</p>}
      </header>

      <div className="tabs" role="tablist">
        {tabs.map((t) => (
          <button key={t.key} role="tab" aria-selected={tab === t.key}
                  className={tab === t.key ? "active" : ""} onClick={() => setTab(t.key)}>
            {t.label}
          </button>
        ))}
      </div>

      {tabs.length === 2 && Object.keys(info.relatedCounts).length === 0 && (
        <p className="empty">No relationships for {info.entity.name} are in the data yet.</p>
      )}

      {tab === "EFFECTS" && <EffectsView key={`${typePath}/${name}`} name={name} />}
      {TYPES[tab] && (
        <RelationTable
          key={`${typePath}/${name}/${tab}`}
          load={(page) => related(typePath, name, tab, page)}
          filename={`${name}-${TYPES[tab].plural}`}
          emptyText={`No ${TYPES[tab].plural} linked to ${info.entity.name} yet.`}
        />
      )}
      {tab === "PAPERS" && (
        <PublicationsTable key={`${typePath}/${name}`} load={() => publications(typePath, name)} />
      )}
      {tab === "GRAPH" && <GraphView key={`${typePath}/${name}`} typePath={typePath} name={name} />}
    </article>
  );
}
