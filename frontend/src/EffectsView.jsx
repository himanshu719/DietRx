import { useEffect, useState } from "react";
import { effects } from "./api";
import { EntityLink, Source } from "./RelationTable";
import "./effects.css";
import "./reasons.css";

const PAPER_LABEL = {
  positive: "Positive in papers",
  negative: "Negative in papers",
  neutral: "No clear effect in papers",
  mixed: "Mixed results in papers",
};

/** "decreases expression" -> arrow + words, so the direction on the gene is easy to scan. */
function Direction({ action }) {
  const up = /^increase/i.test(action);
  const down = /^decrease/i.test(action);
  return (
    <span className="dir">
      {(up || down) && <span aria-hidden="true">{up ? "↑ " : "↓ "}</span>}
      {action}
    </span>
  );
}

function GeneRow({ g }) {
  return (
    <li className="gene-row">
      <EntityLink e={g.chemical} />
      <span className="arrow" aria-hidden="true">→</span>
      <Direction action={g.action} />
      <span className="arrow" aria-hidden="true">→</span>
      <EntityLink e={g.gene} />
      {g.geneFullName && <span className="muted">{g.geneFullName}</span>}
      <span className="src">{g.sources.map((s) => <Source key={s} id={s} />)}</span>
      {g.viaFood && <span className="via-food">from {g.viaFood.name}</span>}
      {g.reason && <p className="reason">{g.reason}</p>}
    </li>
  );
}

function DiseaseCard({ d, food }) {
  const therapeutic = d.chemicals.some((c) => c.evidenceType === "therapeutic");
  return (
    <li className={`effect-card paper-${d.paperAssociation ?? "none"}`}>
      <div className="effect-head">
        <h3><EntityLink e={d.disease} /></h3>
        <div className="badges">
          {d.paperAssociation
            ? <span className={`badge paper-${d.paperAssociation}`}>{PAPER_LABEL[d.paperAssociation]}</span>
            : <span className="badge inferred">Through chemicals and genes only</span>}
          {therapeutic && <span className="badge therapeutic">Therapeutic chemical</span>}
        </div>
      </div>

      {d.papers.length > 0 && (
        <p className="muted">
          Paper evidence: {d.papers.map((p, i) => (
            <span key={i} className="paper">
              {p.pmid ? <Source id={p.pmid} /> : p.source}
              {` (${p.association})`}{i < d.papers.length - 1 ? "; " : ""}
            </span>
          ))}
        </p>
      )}

      {d.chemicals.length > 0 && (
        <>
          <h4>Chemicals in {food} linked to this disease</h4>
          <ul className="chem-list">
            {d.chemicals.map((c, i) => (
              <li key={i}><EntityLink e={c.chemical} /><small>{c.evidenceType}</small>{c.viaFood && <small className="via-food">from {c.viaFood.name}</small>}</li>
            ))}
          </ul>
        </>
      )}

      {d.genes.length > 0 && (
        <>
          <h4>Effect on genes associated with this disease</h4>
          <ul className="gene-list">
            {d.genes.map((g, i) => <GeneRow key={i} g={g} />)}
          </ul>
        </>
      )}
    </li>
  );
}

/** The "health effects" tab of a food page. Loads GET /foods/{name}/effects. */
export default function EffectsView({ name }) {
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);
  const [onlyPositive, setOnlyPositive] = useState(false);

  useEffect(() => {
    let stale = false;
    setData(null); setError(null);
    effects(name)
      .then((d) => { if (!stale) setData(d); })
      .catch((e) => { if (!stale) setError(e.message); });
    return () => { stale = true; };
  }, [name]);

  if (error) return <p className="error" role="alert">{error}</p>;
  if (!data) return <p className="status">Loading…</p>;

  const food = data.food.name;
  const positive = data.diseases.filter((d) => d.paperAssociation === "positive");
  const shown = onlyPositive ? positive : data.diseases;

  if (data.diseases.length === 0 && data.otherGenes.length === 0) {
    return <p className="empty">No diseases or gene effects are linked to {food} in the data yet.</p>;
  }

  return (
    <>
      <p className="effects-note">
        Diseases linked to {food}, with direct paper evidence first. Gene effects show what the
        chemicals in {food} do to genes associated with each disease. The data records the direction
        of the change on the gene, not whether that change is good or bad for the disease.
      </p>

      {data.ingredients.length > 0 && (
        <p className="ingredients">
          {food} is analysed through its ingredients: {data.ingredients.map((e, i) => (
            <span key={e.id}><EntityLink e={e} />{i < data.ingredients.length - 1 ? ", " : ""}</span>
          ))}.
        </p>
      )}

      <div className="effects-bar">
        <span>Top {data.diseases.length} of {data.totalDiseases} linked diseases · {positive.length} with positive paper evidence</span>
        <label>
          <input type="checkbox" checked={onlyPositive} onChange={(e) => setOnlyPositive(e.target.checked)} />
          Only positive paper evidence
        </label>
      </div>

      {shown.length === 0
        ? <p className="empty">No disease has positive paper evidence for {food} in the data yet.</p>
        : <ul className="effect-list">{shown.map((d) => <DiseaseCard key={d.disease.id} d={d} food={food} />)}</ul>}

      {!onlyPositive && data.otherGenes.length > 0 && (
        <section>
          <h2>Other gene effects of {food}</h2>
          <p className="muted">Genes its chemicals act on that are not linked to a disease in the data yet.</p>
          <ul className="gene-list effect-card">
            {data.otherGenes.map((g, i) => <GeneRow key={i} g={g} />)}
          </ul>
        </section>
      )}
    </>
  );
}
