-- Entities
CREATE TABLE food (
    id              BIGSERIAL PRIMARY KEY,
    name            TEXT NOT NULL UNIQUE,          -- store lower-case canonical names
    category        TEXT,
    scientific_name TEXT,
    foodb_id        TEXT,
    description     TEXT
);
CREATE TABLE food_synonym (
    food_id  BIGINT NOT NULL REFERENCES food(id) ON DELETE CASCADE,
    synonym  TEXT   NOT NULL,
    PRIMARY KEY (food_id, synonym)
);
CREATE TABLE chemical (
    id          BIGSERIAL PRIMARY KEY,
    name        TEXT NOT NULL UNIQUE,
    cas_number  TEXT,
    description TEXT
);
CREATE TABLE gene (
    id          BIGSERIAL PRIMARY KEY,
    symbol      TEXT NOT NULL UNIQUE,
    full_name   TEXT,
    description TEXT
);
CREATE TABLE disease (
    id          BIGSERIAL PRIMARY KEY,
    name        TEXT NOT NULL UNIQUE,
    description TEXT
);

-- Phase 1: food -> chemical (FooDB)
CREATE TABLE food_chemical (
    food_id     BIGINT NOT NULL REFERENCES food(id) ON DELETE CASCADE,
    chemical_id BIGINT NOT NULL REFERENCES chemical(id) ON DELETE CASCADE,
    source      TEXT,
    PRIMARY KEY (food_id, chemical_id)
);

-- Phase 2: chemical -> gene / disease, gene -> disease (CTD)
CREATE TABLE chemical_gene (
    chemical_id BIGINT NOT NULL REFERENCES chemical(id) ON DELETE CASCADE,
    gene_id     BIGINT NOT NULL REFERENCES gene(id) ON DELETE CASCADE,
    action      TEXT NOT NULL,                      -- e.g. 'decreases expression'
    source      TEXT,                               -- PubMed ID or dataset name
    PRIMARY KEY (chemical_id, gene_id, action)
);
CREATE TABLE chemical_disease (
    chemical_id   BIGINT NOT NULL REFERENCES chemical(id) ON DELETE CASCADE,
    disease_id    BIGINT NOT NULL REFERENCES disease(id) ON DELETE CASCADE,
    evidence_type TEXT NOT NULL DEFAULT 'curated',  -- 'therapeutic', 'marker', ...
    source        TEXT,
    PRIMARY KEY (chemical_id, disease_id, evidence_type)
);
CREATE TABLE gene_disease (
    gene_id    BIGINT NOT NULL REFERENCES gene(id) ON DELETE CASCADE,
    disease_id BIGINT NOT NULL REFERENCES disease(id) ON DELETE CASCADE,
    source     TEXT,
    PRIMARY KEY (gene_id, disease_id)
);

-- Phase 3: direct food -> disease evidence from papers (text-mined)
CREATE TABLE publication (
    pmid    TEXT PRIMARY KEY,
    title   TEXT,
    journal TEXT,
    year    INT
);
CREATE TABLE food_disease (
    id          BIGSERIAL PRIMARY KEY,
    food_id     BIGINT NOT NULL REFERENCES food(id) ON DELETE CASCADE,
    disease_id  BIGINT NOT NULL REFERENCES disease(id) ON DELETE CASCADE,
    association TEXT NOT NULL CHECK (association IN ('positive','negative','neutral')),
    pmid        TEXT REFERENCES publication(pmid),  -- NULL for sample rows
    sentence    TEXT,
    source      TEXT
);

CREATE INDEX idx_food_chemical_chem   ON food_chemical(chemical_id);
CREATE INDEX idx_chem_gene_gene       ON chemical_gene(gene_id);
CREATE INDEX idx_chem_disease_disease ON chemical_disease(disease_id);
CREATE INDEX idx_gene_disease_disease ON gene_disease(disease_id);
CREATE INDEX idx_food_disease_food    ON food_disease(food_id);
CREATE INDEX idx_food_disease_disease ON food_disease(disease_id);
CREATE INDEX idx_food_lower_name      ON food(lower(name));
CREATE INDEX idx_chemical_lower_name  ON chemical(lower(name));
CREATE INDEX idx_gene_lower_symbol    ON gene(lower(symbol));
CREATE INDEX idx_disease_lower_name   ON disease(lower(name));
