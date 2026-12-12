import "./graph-legend.css";
import { useEffect, useRef, useState } from "react";
import cytoscape from "cytoscape";
import { useNavigate } from "react-router-dom";
import { graph } from "./api";
import { TYPES, entityUrl } from "./types";

const ORDER = ["FOOD", "CHEMICAL", "GENE", "DISEASE"];
const COL_GAP = 270;
const ROW_GAP = 40;

/** Puts each node type in its own column and orders rows so connected nodes sit close together. */
function layout(nodes, edges) {
  const cols = ORDER.map((t) => nodes.filter((n) => n.type === t));
  const rowOf = new Map();
  cols.forEach((col, c) => {
    if (c > 0) {
      const score = (n) => {
        const rows = edges
          .filter((e) => e.source === n.id || e.target === n.id)
          .map((e) => rowOf.get(e.source === n.id ? e.target : e.source))
          .filter((r) => r !== undefined);
        return rows.length ? rows.reduce((a, b) => a + b, 0) / rows.length : Infinity;
      };
      col.sort((a, b) => score(a) - score(b) || a.label.localeCompare(b.label));
    }
    col.forEach((n, i) => rowOf.set(n.id, i));
  });
  const tallest = Math.max(...cols.map((c) => c.length), 1);
  const pos = {};
  cols.forEach((col, c) => {
    const top = ((tallest - col.length) * ROW_GAP) / 2;
    col.forEach((n, i) => { pos[n.id] = { x: c * COL_GAP, y: top + i * ROW_GAP }; });
  });
  return { pos, height: Math.max(360, tallest * ROW_GAP + 80) };
}

/** Draws the /graph response in four columns. Hover a node to see its links; click to open it. */
export default function GraphView({ typePath, name }) {
  const box = useRef(null);
  const navigate = useNavigate();
  const [error, setError] = useState(null);
  const [empty, setEmpty] = useState(false);
  const [height, setHeight] = useState(420);
  const [present, setPresent] = useState([]);

  useEffect(() => {
    let cy;
    let stale = false;
    graph(typePath, name)
      .then((g) => {
        if (stale) return;
        if (g.edges.length === 0) { setEmpty(true); return; }
        const { pos, height: h } = layout(g.nodes, g.edges);
        setHeight(h);
        setPresent(ORDER.filter((t) => g.nodes.some((n) => n.type === t)));
        const rootLabel = name.toLowerCase();
        cy = cytoscape({
          container: box.current,
          elements: [
            ...g.nodes.map((n) => ({
              data: { id: n.id, label: n.label, type: n.type, color: TYPES[n.type].color,
                      root: n.label.toLowerCase() === rootLabel ? 1 : 0 },
              position: pos[n.id],
            })),
            ...g.edges.map((e, i) => ({ data: { id: `e${i}`, source: e.source, target: e.target, label: e.label } })),
          ],
          layout: { name: "preset", fit: true, padding: 24 },
          minZoom: 0.4, maxZoom: 2.5,
          style: [
            { selector: "node", style: {
                label: "data(label)", "background-color": "data(color)", color: "#16231C",
                "font-size": 12, "text-valign": "center", "text-halign": "right", "text-margin-x": 9,
                width: 18, height: 18, "border-width": 2, "border-color": "#fff" } },
            { selector: "node[root = 1]", style: { width: 28, height: 28, "font-weight": 700, "border-color": "#16231C" } },
            { selector: "edge", style: {
                width: 1.4, "line-color": "#B9C5BE", "curve-style": "bezier", opacity: 0.55,
                "target-arrow-shape": "triangle", "target-arrow-color": "#B9C5BE", "arrow-scale": 0.8 } },
            { selector: ".dim", style: { opacity: 0.12 } },
            { selector: "edge.hl", style: {
                opacity: 1, width: 2.4, "line-color": "#16231C", "target-arrow-color": "#16231C",
                label: "data(label)", "font-size": 11, color: "#16231C", "text-rotation": "autorotate",
                "text-background-color": "#fff", "text-background-opacity": 1, "text-background-padding": 3 } },
            { selector: "node.hl", style: { opacity: 1 } },
          ],
        });
        cy.on("mouseover", "node", (ev) => {
          const keep = ev.target.closedNeighborhood();
          cy.elements().addClass("dim");
          keep.removeClass("dim").addClass("hl");
        });
        cy.on("mouseout", "node", () => cy.elements().removeClass("dim hl"));
        cy.on("tap", "node", (ev) => {
          const d = ev.target.data();
          navigate(entityUrl(d.type, d.label));
        });
      })
      .catch((e) => { if (!stale) setError(e.message); });
    return () => { stale = true; if (cy) cy.destroy(); };
  }, [typePath, name, navigate]);

  if (error) return <p className="error" role="alert">{error}</p>;
  if (empty) return <p className="empty">Nothing to draw yet: no curated links for this entry.</p>;
  return (
    <>
      <div className="graph-legend">
        {present.map((t) => (
          <span key={t}><i style={{ background: TYPES[t].color }} />{TYPES[t].label}</span>
        ))}
      </div>
      <div ref={box} className="graph" style={{ height }} />
      <p className="muted">Hover a node to see how it connects and what each link means. Click a node to open it.</p>
    </>
  );
}
