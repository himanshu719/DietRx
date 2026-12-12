// One place that knows how each entity type looks and where it lives in the URL.
export const TYPES = {
  FOOD:     { path: "foods",     label: "food",     plural: "foods",     color: "#B7791F" },
  CHEMICAL: { path: "chemicals", label: "chemical", plural: "chemicals", color: "#2B6CB0" },
  GENE:     { path: "genes",     label: "gene",     plural: "genes",     color: "#2F855A" },
  DISEASE:  { path: "diseases",  label: "disease",  plural: "diseases",  color: "#B03A48" },
};

export const typeFromPath = (path) =>
  Object.keys(TYPES).find((k) => TYPES[k].path === path);

export const entityUrl = (type, name) =>
  `/${TYPES[type].path}/${encodeURIComponent(name)}`;
