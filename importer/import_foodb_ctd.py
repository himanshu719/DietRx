#!/usr/bin/env python3
"""
One-off bulk import of FooDB (foods, chemicals, food-chemical links) and the CTD tables that ship inside the
FooDB CSV bundle (chemical-gene, chemical-disease, gene-disease) into the DietRx schema (V1__schema.sql).

    pip install "psycopg[binary]"
    python import_foodb_ctd.py --dir <folder with Food.csv> --dsn postgresql://postgres:devpass@localhost:5432/dietrx --reset

Run it after the backend has started once, so Flyway has created the tables. --reset EMPTIES every data table first
(including the hand-typed sample data from V3/V4).

Scope decisions, all deliberate:
  * CTD rows are kept only for chemicals that occur in a food, matched by CAS number, then by name or synonym.
  * Chemical-gene and chemical-disease rows are kept for HUMAN evidence only (CTD also holds rat, mouse, cell lines).
  * Chemical-gene rows are kept only when the interaction is a single "increases/decreases <something>" action.
  * Gene-disease rows are kept only for genes that a food chemical acts on.
  * gene_disease.role stays NULL: nothing in these files says whether a gene promotes or protects against a disease.
"""
import argparse, csv, re, sys, time
from collections import defaultdict
import psycopg

csv.field_size_limit(sys.maxsize)
CAS = re.compile(r"^\d{2,7}-\d{2}-\d$")
# Common Indian names so people can search them (only applied when the food exists in FooDB).
EXTRA_SYNONYMS = {
    "turmeric": ["haldi"], "ginger": ["adrak"], "garlic": ["lahsun"], "onion": ["pyaz"], "tomato": ["tamatar"],
    "black pepper": ["kali mirch"], "cumin": ["jeera"], "coriander": ["dhania"], "cardamom": ["elaichi"],
    "clove": ["laung"], "cinnamon": ["dalchini"], "fenugreek": ["methi"], "mustard": ["sarson"],
    "potato": ["aloo"], "spinach": ["palak"], "cauliflower": ["gobi"], "eggplant": ["baingan", "brinjal"],
    "okra": ["bhindi"], "chickpea": ["chana"], "mung bean": ["moong"], "lentil": ["masoor"],
}
DATA_TABLES = ["food", "food_synonym", "chemical", "gene", "disease", "food_chemical", "chemical_gene",
               "chemical_disease", "gene_disease", "publication", "food_disease", "food_ingredient", "finding"]


def log(msg):
    print(f"[{time.strftime('%H:%M:%S')}] {msg}", flush=True)


def csv_rows(path, skip_comments=False):
    with open(path, newline="", encoding="utf-8") as f:
        lines = (l for l in f if not l.startswith("#")) if skip_comments else f
        yield from csv.reader(lines)


def copy(cur, table_cols, rows):
    n = 0
    with cur.copy(f"COPY {table_cols} FROM STDIN") as cp:
        for r in rows:
            cp.write_row(r)
            n += 1
    return n


def pmid_source(pmids):
    nums = sorted({p for p in pmids if p.isdigit()}, key=int)
    return "|".join(nums[:5]) or "CTD"


def split_pmids(cell):
    return [p for p in cell.split("|") if p]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dir", required=True, help="folder containing Food.csv, Compound.csv, Content.csv, CTD_*.csv")
    ap.add_argument("--dsn", default="postgresql://postgres:devpass@localhost:5432/dietrx")
    ap.add_argument("--reset", action="store_true", help="empty all data tables first (required if they hold data)")
    ap.add_argument("--linked-only", action="store_true",
                    help="keep only chemicals that have a gene or disease link (about 10x smaller; fits a 0.5 GB host)")
    a = ap.parse_args()
    d = a.dir.rstrip("/\\") + "/"

    with psycopg.connect(a.dsn) as conn:
        cur = conn.cursor()
        if cur.execute("SELECT count(*) FROM food").fetchone()[0] > 0:
            if not a.reset:
                sys.exit("Tables already hold data. Re-run with --reset to empty them first.")
        if a.reset:
            have = {r[0] for r in cur.execute(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'").fetchall()}
            cur.execute("TRUNCATE " + ", ".join(t for t in DATA_TABLES if t in have) + " RESTART IDENTITY CASCADE")
            log("emptied data tables")

        # ---- foods ----
        name_of, rows, seen, sci = {}, [], set(), {}
        it = csv_rows(d + "Food.csv"); h = {c: i for i, c in enumerate(next(it))}
        for r in it:
            name = r[h["name"]].strip().lower()
            if not name:
                continue
            name_of[r[h["id"]]] = name
            if name in seen:
                continue
            seen.add(name)
            sciname = r[h["name_scientific"]].strip()
            sci[name] = sciname
            rows.append((name, r[h["food_group"]] or None, sciname or None, r[h["public_id"]] or None,
                         r[h["description"]] or None))
        copy(cur, "food (name, category, scientific_name, foodb_id, description)", rows)
        food_id = dict(cur.execute("SELECT name, id FROM food").fetchall())
        syn = {(food_id[n], s.lower()) for n, s in sci.items() if s and s.lower() != n}
        for n, extra in EXTRA_SYNONYMS.items():
            if n in food_id:
                syn |= {(food_id[n], e) for e in extra}
        copy(cur, "food_synonym (food_id, synonym)", sorted(syn))
        log(f"foods: {len(food_id)}  synonyms: {len(syn)}")

        # ---- food <-> compound pairs (Content.csv is ~5M rows, so stream it) ----
        pairs = set()
        it = csv_rows(d + "Content.csv"); h = {c: i for i, c in enumerate(next(it))}
        ist, ifood, isrc = h["source_type"], h["food_id"], h["source_id"]
        for r in it:
            if r[ist] == "Compound" and r[ifood] in name_of:
                pairs.add((r[ifood], r[isrc]))
        used = {c for _, c in pairs}
        log(f"distinct food-compound pairs: {len(pairs)}  compounds used: {len(used)}")

        # ---- chemicals ----
        comp_key, chem_rows, seen = {}, [], set()
        it = csv_rows(d + "Compound.csv"); next(it)
        for r in it:
            if r[0] not in used:
                continue
            name = r[2].strip()
            key = name.lower()
            if not key:
                continue
            comp_key[r[0]] = key
            if key in seen:
                continue
            seen.add(key)
            # The cas_number column is misaligned in this release (it can hold a SMILES string): find the real CAS.
            cas = next((x.strip() for x in r[3:12] if CAS.match(x.strip())), None)
            chem_rows.append((name, cas))
        copy(cur, "chemical (name, cas_number)", chem_rows)
        chem_id = {k: i for i, k in cur.execute("SELECT id, lower(name) FROM chemical").fetchall()}
        log(f"chemicals: {len(chem_id)}")

        fc_rows = sorted({(food_id[name_of[f]], chem_id[comp_key[c]], "FooDB")
                          for f, c in pairs if c in comp_key and name_of[f] in food_id})

        # ---- lookup tables used to match CTD chemicals to ours ----
        by_cas = {}
        for cid, cas in cur.execute("SELECT id, cas_number FROM chemical WHERE cas_number IS NOT NULL").fetchall():
            by_cas.setdefault(cas, cid)
        by_name = dict((k, v) for k, v in chem_id.items())
        by_syn = {}
        it = csv_rows(d + "CompoundSynonym.csv"); h = {c: i for i, c in enumerate(next(it))}
        for r in it:
            if r[h["source_type"]] == "Compound" and r[h["source_id"]] in comp_key:
                s = r[h["synonym"]].strip().lower()
                cid = chem_id[comp_key[r[h["source_id"]]]]
                if s and s not in by_name:
                    by_syn[s] = cid if by_syn.get(s, cid) == cid else None  # None = ambiguous, never match
        def match(name, cas):
            return (by_cas.get(cas) if cas else None) or by_name.get(name.lower()) or by_syn.get(name.lower())

        # ---- CTD chemical -> gene (human, single increases/decreases action) ----
        cg = defaultdict(set)
        for r in csv_rows(d + "CTD_chem_gene_ixns.csv", skip_comments=True):
            if r[7] != "9606" or "|" in r[9] or not re.match(r"(increases|decreases)\^", r[9]):
                continue
            cid = match(r[0], r[2])
            if cid:
                cg[(cid, r[3], r[9].replace("^", " "))].update(split_pmids(r[10]))
        genes = sorted({g for _, g, _ in cg})
        log(f"chemical-gene facts: {len(cg)}  genes: {len(genes)}")

        # ---- CTD chemical -> disease (human) ----
        cd = defaultdict(set)
        for r in csv_rows(d + "CTD_curated_chemicals_diseases.csv", skip_comments=True):
            if "Homo sapiens" not in r[6] or not r[5]:
                continue
            cid = match(r[0], r[2])
            if cid:
                cd[(cid, r[3], r[5])].update(split_pmids(r[7]))

        # ---- CTD gene -> disease (human, only genes we hold) ----
        geneset = set(genes)
        gd = defaultdict(set)
        for r in csv_rows(d + "CTD_curated_genes_diseases.csv", skip_comments=True):
            if r[0] in geneset and ("Homo sapiens" in r[5] or r[6]):
                gd[(r[0], r[2])].update(split_pmids(r[7]))

        if a.linked_only:
            linked = {c for c, _, _ in cg} | {c for c, _, _ in cd}
            fc_rows = [r for r in fc_rows if r[1] in linked]
        copy(cur, "food_chemical (food_id, chemical_id, source)", fc_rows)
        if a.linked_only:
            cur.execute("DELETE FROM chemical WHERE id NOT IN (SELECT chemical_id FROM food_chemical)")
        log(f"food-chemical links kept: {len(fc_rows)}")

        diseases = sorted({x for _, x, _ in cd} | {x for _, x in gd})
        copy(cur, "gene (symbol)", [(g,) for g in genes])
        copy(cur, "disease (name)", [(x,) for x in diseases])
        gene_id = dict((s, i) for i, s in cur.execute("SELECT id, symbol FROM gene").fetchall())
        dis_id = dict((s, i) for i, s in cur.execute("SELECT id, name FROM disease").fetchall())

        copy(cur, "chemical_gene (chemical_id, gene_id, action, source)",
             [(c, gene_id[g], act, pmid_source(p)) for (c, g, act), p in cg.items()])
        copy(cur, "chemical_disease (chemical_id, disease_id, evidence_type, source)",
             [(c, dis_id[x], ev, pmid_source(p)) for (c, x, ev), p in cd.items()])
        copy(cur, "gene_disease (gene_id, disease_id, source)",
             [(gene_id[g], dis_id[x], pmid_source(p)) for (g, x), p in gd.items()])
        log(f"diseases: {len(diseases)}  chemical-disease: {len(cd)}  gene-disease: {len(gd)}")

        conn.commit()
        conn.autocommit = True
        conn.execute("ANALYZE")
        log("done")


if __name__ == "__main__":
    main()
