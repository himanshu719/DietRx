-- 1. Dishes: a food row with category 'dish' made of other foods (dal -> turmeric, garlic, ...).
CREATE TABLE food_ingredient (
    dish_id       BIGINT NOT NULL REFERENCES food(id) ON DELETE CASCADE,
    ingredient_id BIGINT NOT NULL REFERENCES food(id) ON DELETE CASCADE,
    PRIMARY KEY (dish_id, ingredient_id),
    CHECK (dish_id <> ingredient_id)
);

-- 2. Whether a gene being MORE active pushes a disease up ('promotes') or down ('protects').
--    NULL means unknown; the UI then shows no increase/decrease reasoning for that gene.
ALTER TABLE gene_disease ADD COLUMN role TEXT CHECK (role IN ('promotes', 'protects'));

-- 3. Staging table for findings extracted from papers, structured (CSV/JSON) or text-mined.
--    Rows start as 'pending'; a reviewed row is promoted into the curated tables.
CREATE TABLE finding (
    id           BIGSERIAL PRIMARY KEY,
    subject_type TEXT NOT NULL CHECK (subject_type IN ('FOOD','CHEMICAL','GENE','DISEASE')),
    subject_name TEXT NOT NULL,
    relation     TEXT NOT NULL,              -- e.g. 'decreases expression', 'positive association'
    object_type  TEXT NOT NULL CHECK (object_type IN ('FOOD','CHEMICAL','GENE','DISEASE')),
    object_name  TEXT NOT NULL,
    pmid         TEXT,
    sentence     TEXT,                        -- the exact sentence the finding came from
    method       TEXT NOT NULL CHECK (method IN ('structured','text-mined','manual')),
    confidence   NUMERIC(4,3),                -- extractor score, NULL for structured/manual
    status       TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending','approved','rejected')),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_finding_status ON finding(status);

-- ILLUSTRATIVE sample data, same caveat as V3 (hand-typed, not from a dataset).
INSERT INTO food (name, category) VALUES ('dal', 'dish');
INSERT INTO food_synonym (food_id, synonym) SELECT id, 'daal' FROM food WHERE name = 'dal';
INSERT INTO food_ingredient (dish_id, ingredient_id)
SELECT d.id, i.id FROM food d JOIN food i ON i.name IN ('turmeric','garlic','onion','tomato','chili pepper')
WHERE d.name = 'dal';

UPDATE gene_disease gd SET role = 'promotes'
FROM gene g, disease d
WHERE g.id = gd.gene_id AND d.id = gd.disease_id
  AND ((g.symbol IN ('TNF','IL6') AND d.name = 'Rheumatoid arthritis')
    OR (g.symbol = 'TNF' AND d.name = 'Crohn disease')
    OR (g.symbol IN ('PTGS2','EGFR') AND d.name = 'Colorectal cancer')
    OR (g.symbol = 'EGFR' AND d.name = 'Breast cancer'));
