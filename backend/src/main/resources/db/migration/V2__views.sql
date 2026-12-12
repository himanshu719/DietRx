-- One row per entity, whatever its type.
CREATE VIEW v_entity AS
SELECT 'FOOD' AS type, f.id, f.name,
       concat_ws('. ', 'Scientific name: ' || f.scientific_name, f.description) AS description
FROM food f
UNION ALL SELECT 'CHEMICAL', c.id, c.name, c.description FROM chemical c
UNION ALL SELECT 'GENE', g.id, g.symbol, concat_ws('. ', g.full_name, g.description) FROM gene g
UNION ALL SELECT 'DISEASE', d.id, d.name, d.description FROM disease d;

-- Every name an entity can be found by (canonical name, synonyms, gene full name).
CREATE VIEW v_search AS
SELECT 'FOOD' AS type, f.id, f.name, f.name AS alias FROM food f
UNION ALL SELECT 'FOOD', f.id, f.name, s.synonym FROM food_synonym s JOIN food f ON f.id = s.food_id
UNION ALL SELECT 'CHEMICAL', c.id, c.name, c.name FROM chemical c
UNION ALL SELECT 'GENE', g.id, g.symbol, g.symbol FROM gene g
UNION ALL SELECT 'GENE', g.id, g.symbol, g.full_name FROM gene g WHERE g.full_name IS NOT NULL
UNION ALL SELECT 'DISEASE', d.id, d.name, d.name FROM disease d;

-- Every relationship, in both directions, in one shape.
-- ft/fid/fname = "from" end, tt/tid/tname = "to" end.
CREATE VIEW v_edge AS
-- food <-> chemical
SELECT 'FOOD' AS ft, f.id AS fid, f.name AS fname, 'CHEMICAL' AS tt, c.id AS tid, c.name AS tname,
       'contains' AS relation, 'curated' AS evidence_type, fc.source AS source
FROM food_chemical fc JOIN food f ON f.id = fc.food_id JOIN chemical c ON c.id = fc.chemical_id
UNION ALL
SELECT 'CHEMICAL', c.id, c.name, 'FOOD', f.id, f.name, 'found in', 'curated', fc.source
FROM food_chemical fc JOIN food f ON f.id = fc.food_id JOIN chemical c ON c.id = fc.chemical_id
-- chemical <-> gene
UNION ALL
SELECT 'CHEMICAL', c.id, c.name, 'GENE', g.id, g.symbol, cg.action, 'curated', cg.source
FROM chemical_gene cg JOIN chemical c ON c.id = cg.chemical_id JOIN gene g ON g.id = cg.gene_id
UNION ALL
SELECT 'GENE', g.id, g.symbol, 'CHEMICAL', c.id, c.name, cg.action, 'curated', cg.source
FROM chemical_gene cg JOIN chemical c ON c.id = cg.chemical_id JOIN gene g ON g.id = cg.gene_id
-- chemical <-> disease
UNION ALL
SELECT 'CHEMICAL', c.id, c.name, 'DISEASE', d.id, d.name, 'associated with', cd.evidence_type, cd.source
FROM chemical_disease cd JOIN chemical c ON c.id = cd.chemical_id JOIN disease d ON d.id = cd.disease_id
UNION ALL
SELECT 'DISEASE', d.id, d.name, 'CHEMICAL', c.id, c.name, 'associated with', cd.evidence_type, cd.source
FROM chemical_disease cd JOIN chemical c ON c.id = cd.chemical_id JOIN disease d ON d.id = cd.disease_id
-- gene <-> disease
UNION ALL
SELECT 'GENE', g.id, g.symbol, 'DISEASE', d.id, d.name, 'associated with', 'curated', gd.source
FROM gene_disease gd JOIN gene g ON g.id = gd.gene_id JOIN disease d ON d.id = gd.disease_id
UNION ALL
SELECT 'DISEASE', d.id, d.name, 'GENE', g.id, g.symbol, 'associated with', 'curated', gd.source
FROM gene_disease gd JOIN gene g ON g.id = gd.gene_id JOIN disease d ON d.id = gd.disease_id
-- food <-> disease (direct, from papers)
UNION ALL
SELECT 'FOOD', f.id, f.name, 'DISEASE', d.id, d.name, fd.association || ' association', 'text-mined', coalesce(fd.pmid, fd.source)
FROM food_disease fd JOIN food f ON f.id = fd.food_id JOIN disease d ON d.id = fd.disease_id
UNION ALL
SELECT 'DISEASE', d.id, d.name, 'FOOD', f.id, f.name, fd.association || ' association', 'text-mined', coalesce(fd.pmid, fd.source)
FROM food_disease fd JOIN food f ON f.id = fd.food_id JOIN disease d ON d.id = fd.disease_id
-- food <-> gene (inferred through a chemical)
UNION ALL
SELECT 'FOOD', f.id, f.name, 'GENE', g.id, g.symbol, 'via ' || c.name || ': ' || cg.action, 'inferred', cg.source
FROM food_chemical fc JOIN chemical_gene cg ON cg.chemical_id = fc.chemical_id
     JOIN food f ON f.id = fc.food_id JOIN chemical c ON c.id = fc.chemical_id JOIN gene g ON g.id = cg.gene_id
UNION ALL
SELECT 'GENE', g.id, g.symbol, 'FOOD', f.id, f.name, 'via ' || c.name || ': ' || cg.action, 'inferred', cg.source
FROM food_chemical fc JOIN chemical_gene cg ON cg.chemical_id = fc.chemical_id
     JOIN food f ON f.id = fc.food_id JOIN chemical c ON c.id = fc.chemical_id JOIN gene g ON g.id = cg.gene_id
-- food <-> disease (inferred through a chemical)
UNION ALL
SELECT 'FOOD', f.id, f.name, 'DISEASE', d.id, d.name, 'via ' || c.name, 'inferred', cd.source
FROM food_chemical fc JOIN chemical_disease cd ON cd.chemical_id = fc.chemical_id
     JOIN food f ON f.id = fc.food_id JOIN chemical c ON c.id = fc.chemical_id JOIN disease d ON d.id = cd.disease_id
UNION ALL
SELECT 'DISEASE', d.id, d.name, 'FOOD', f.id, f.name, 'via ' || c.name, 'inferred', cd.source
FROM food_chemical fc JOIN chemical_disease cd ON cd.chemical_id = fc.chemical_id
     JOIN food f ON f.id = fc.food_id JOIN chemical c ON c.id = fc.chemical_id JOIN disease d ON d.id = cd.disease_id;
