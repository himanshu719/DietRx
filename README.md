# DietRx Explorer

Spring Boot + PostgreSQL backend and a React frontend for exploring links between
foods, chemicals, genes and diseases.

    React (Vite)  ->  Spring Boot REST API  ->  PostgreSQL (Docker)

## Run it

    docker compose up -d                 # PostgreSQL 16, db=dietrx, user=postgres, password=devpass
    cd backend && ./mvnw spring-boot:run # API on http://localhost:8080 (Flyway creates the schema + sample data)
    cd frontend && npm install && npm run dev   # UI on http://localhost:5173

Try: http://localhost:8080/api/v1/foods/turmeric/related?to=GENE

`./mvnw test` needs the database running, because the existing context test boots the app.

## Using it inside your existing IntelliJ project

`backend/` is your DietRx project with the empty stubs replaced. Copy `backend/src`,
`backend/data` and `backend/pom.xml` over your repo (the only pom change is adding
`spring-boot-starter-jdbc`), then delete the empty `model/` and `repo/` packages.

## API (all GET, JSON)

| Path | Returns |
|---|---|
| `/api/v1/search?q=tur&type=FOOD` | autocomplete: `[{type,id,name}]` (type optional) |
| `/api/v1/stats` | entity counts |
| `/api/v1/{type}?page=0&size=24` | browse; `{type}` = foods, chemicals, genes, diseases |
| `/api/v1/{type}/{name}` | header: description, synonyms, `relatedCounts` |
| `/api/v1/{type}/{name}/related?to=GENE&page=0&size=20` | paged `Relation` rows |
| `/api/v1/{type}/{name}/graph?depth=2` | `{nodes, edges}` for Cytoscape |
| `/api/v1/{type}/{name}/publications` | direct food-disease evidence (foods, diseases) |
| `/api/v1/dietrx/...` | DietRx-style names: food, chemical-details, gene-source, disease-chemicals, publication, disease, disease/publicationsDisease |

Errors are `{status, title, detail}`. Names match case-insensitively and by synonym
(`/foods/haldi` finds turmeric).

How the data is organised: base tables hold one fact each (food_chemical, chemical_gene,
chemical_disease, gene_disease, food_disease). Three SQL views (`V2__views.sql`) turn them into
one edge list in both directions, so adding a new kind of link means adding one SELECT to
`v_edge`. Food-to-gene and food-to-disease links found by going through a chemical are
marked `inferred`.

## Data: what is real and what is not

* `V3__sample_data.sql` is hand-typed illustrative data (15 foods) so the UI has something to
  show. It is not from FooDB or CTD, and its food-disease rows have no citations.
* `backend/data/foods.csv` lists 60 foods; the app loads it on startup (`app.import.foods-csv`).
  Those foods have no chemicals until you import FooDB data.
* Next steps: import FooDB (food -> chemical) and CTD (chemical -> gene / disease) into the same
  tables, then phase 3 (PubMed text mining) into `publication` and `food_disease`.
* Licences: FooDB is CC BY-NC 4.0 and CTD is free for non-commercial use. Credit both and keep
  the raw downloads out of Git.

## Not done yet

* No Swagger UI: springdoc has to match your Spring Boot 4 version, so check its docs first.
* DietRx endpoints all-details, food-interactions, chemical-lexicon, disease/ctd_disease and
  disease/diseaselexicon are not implemented. They need phase 3 data and the Playground's exact response shapes.
* No automated tests beyond your context-load test.
