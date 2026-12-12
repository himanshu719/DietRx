// Every backend call lives here. Components never build URLs themselves.
const BASE = `${import.meta.env.VITE_API_BASE ?? ""}/api/v1`;

async function get(path, params = {}) {
  const qs = new URLSearchParams(params).toString();
  let res;
  try {
    res = await fetch(`${BASE}${path}${qs ? `?${qs}` : ""}`);
  } catch {
    throw new Error("Can't reach the API. Check that the backend is running on port 8080.");
  }
  if (!res.ok) {
    const problem = await res.json().catch(() => ({}));
    throw new Error(problem.detail || `Request failed (${res.status})`);
  }
  return res.json();
}

const enc = encodeURIComponent;

export const search = (q, type) => get("/search", type ? { q, type } : { q });
export const stats = () => get("/stats");
export const browse = (path, size = 60) => get(`/${path}`, { size });
export const detail = (path, name) => get(`/${path}/${enc(name)}`);
export const related = (path, name, to, page = 0, size = 20) =>
  get(`/${path}/${enc(name)}/related`, { to, page, size });
export const publications = (path, name) => get(`/${path}/${enc(name)}/publications`);
export const graph = (path, name, depth = 2) => get(`/${path}/${enc(name)}/graph`, { depth });
export const effects = (name) => get(`/foods/${enc(name)}/effects`);
