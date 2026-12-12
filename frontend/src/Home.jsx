import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import SearchBox from "./SearchBox";
import { browse, stats } from "./api";
import { TYPES, entityUrl } from "./types";

// One path through the data, so a newcomer sees what a result looks like.
const EXAMPLE = [
  { type: "FOOD", name: "turmeric" },
  { via: "contains" },
  { type: "CHEMICAL", name: "curcumin" },
  { via: "decreases expression" },
  { type: "GENE", name: "TNF" },
  { via: "associated with" },
  { type: "DISEASE", name: "Rheumatoid arthritis" },
];

export default function Home() {
  const [counts, setCounts] = useState(null);
  const [foods, setFoods] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    stats().then(setCounts).catch((e) => setError(e.message));
    browse("foods", 60).then((r) => setFoods(r.items)).catch(() => {});
  }, []);

  return (
    <div className="home">
      <h1>Follow a food to the genes and diseases it is linked to</h1>
      <p className="lede">
        Search any food, chemical, gene or disease. Every link comes with its source, and
        links found by going through a chemical are marked as inferred.
      </p>
      <SearchBox />
      {error && <p className="error">{error}</p>}

      <section aria-label="Example path" className="path">
        {EXAMPLE.map((step, i) =>
          step.via ? (
            <span key={i} className="via">{step.via}</span>
          ) : (
            <Link key={i} to={entityUrl(step.type, step.name)} className="chip"
                  style={{ "--c": TYPES[step.type].color }}>
              <small>{TYPES[step.type].label}</small>
              {step.name}
            </Link>
          )
        )}
      </section>

      {counts && (
        <p className="counts">
          {Object.entries(TYPES).map(([k, t]) => (
            <span key={k}><strong>{counts[k] ?? 0}</strong> {t.plural}</span>
          ))}
        </p>
      )}

      {foods && foods.length > 0 && (
        <section>
          <h2>Browse foods</h2>
          <ul className="chips">
            {foods.map((f) => (
              <li key={f.id}><Link to={entityUrl("FOOD", f.name)}>{f.name}</Link></li>
            ))}
          </ul>
        </section>
      )}
    </div>
  );
}
