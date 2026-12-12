import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { search } from "./api";
import { TYPES, entityUrl } from "./types";

export default function SearchBox({ compact = false }) {
  const [q, setQ] = useState("");
  const [type, setType] = useState("");
  const [items, setItems] = useState([]);
  const [active, setActive] = useState(-1);
  const [error, setError] = useState(null);
  const [searched, setSearched] = useState(false);
  const navigate = useNavigate();
  const box = useRef(null);

  useEffect(() => {
    const term = q.trim();
    if (term.length < 2) {
      setItems([]); setSearched(false); setError(null);
      return;
    }
    let stale = false;
    const t = setTimeout(() => {
      search(term, type)
        .then((r) => { if (!stale) { setItems(r); setActive(-1); setSearched(true); setError(null); } })
        .catch((e) => { if (!stale) setError(e.message); });
    }, 250);
    return () => { stale = true; clearTimeout(t); };
  }, [q, type]);

  // close the list when clicking elsewhere
  useEffect(() => {
    const close = (e) => { if (box.current && !box.current.contains(e.target)) setSearched(false); };
    document.addEventListener("mousedown", close);
    return () => document.removeEventListener("mousedown", close);
  }, []);

  const go = (it) => {
    setQ(""); setItems([]); setSearched(false);
    navigate(entityUrl(it.type, it.name));
  };

  const onKeyDown = (e) => {
    if (e.key === "ArrowDown") { e.preventDefault(); setActive((a) => Math.min(a + 1, items.length - 1)); }
    else if (e.key === "ArrowUp") { e.preventDefault(); setActive((a) => Math.max(a - 1, 0)); }
    else if (e.key === "Enter" && items.length) go(items[active >= 0 ? active : 0]);
    else if (e.key === "Escape") setSearched(false);
  };

  return (
    <div className={`search ${compact ? "compact" : ""}`} ref={box}>
      <div className="search-row">
        <input
          role="combobox"
          aria-expanded={searched && items.length > 0}
          aria-label="Search"
          value={q}
          onChange={(e) => setQ(e.target.value)}
          onKeyDown={onKeyDown}
          placeholder={compact ? "Search…" : "Search a food, chemical, gene or disease"}
          autoComplete="off"
        />
        <select aria-label="Filter by type" value={type} onChange={(e) => setType(e.target.value)}>
          <option value="">All types</option>
          {Object.entries(TYPES).map(([k, t]) => <option key={k} value={k}>{t.plural}</option>)}
        </select>
      </div>

      {error && <p className="error" role="alert">{error}</p>}
      {searched && !error && items.length === 0 && (
        <div className="suggest"><p className="empty">Nothing matches “{q.trim()}”. Try a common name such as turmeric or a gene symbol such as TNF.</p></div>
      )}
      {items.length > 0 && searched && (
        <ul className="suggest" role="listbox">
          {items.map((it, i) => (
            <li key={`${it.type}-${it.id}`} role="option" aria-selected={i === active}
                className={i === active ? "active" : ""}
                onMouseEnter={() => setActive(i)} onClick={() => go(it)}>
              <span className="dot" style={{ background: TYPES[it.type].color }} />
              <span>{it.name}</span>
              <span className="kind">{TYPES[it.type].label}</span>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
