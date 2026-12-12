import { Link, Route, Routes, useLocation } from "react-router-dom";
import Home from "./Home";
import EntityPage from "./EntityPage";
import SearchBox from "./SearchBox";

export default function App() {
  const onHome = useLocation().pathname === "/";
  return (
    <>
      <header className="topbar">
        <Link to="/" className="brand">DietRx Explorer</Link>
        {!onHome && <SearchBox compact />}
      </header>
      <main>
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/:typePath/:name" element={<EntityPage />} />
          <Route path="*" element={<p className="empty">Page not found. <Link to="/">Back to search</Link></p>} />
        </Routes>
      </main>
      <footer className="disclaimer">
        These are research associations found in datasets and papers. They are not medical
        advice, and they do not show that eating a food treats or causes a condition.
      </footer>
    </>
  );
}
