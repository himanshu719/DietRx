-- ILLUSTRATIVE SAMPLE DATA for building and testing the UI.
-- Hand-typed, not taken from FooDB or CTD, and the food-disease rows carry no citations.
-- Replace with real imports (see README) before treating anything here as evidence.

INSERT INTO food (name, category, scientific_name) VALUES
 ('turmeric','spice','Curcuma longa'), ('ginger','spice','Zingiber officinale'),
 ('garlic','spice','Allium sativum'), ('black pepper','spice','Piper nigrum'),
 ('chili pepper','spice','Capsicum annuum'), ('cinnamon','spice','Cinnamomum verum'),
 ('clove','spice','Syzygium aromaticum'), ('tomato','vegetable','Solanum lycopersicum'),
 ('broccoli','vegetable','Brassica oleracea var. italica'), ('onion','vegetable','Allium cepa'),
 ('grape','fruit','Vitis vinifera'), ('tea','drink','Camellia sinensis'),
 ('coffee','drink','Coffea arabica'), ('cocoa','drink','Theobroma cacao'),
 ('soybean','pulse','Glycine max');

INSERT INTO food_synonym (food_id, synonym)
SELECT f.id, v.s FROM food f JOIN (VALUES
 ('turmeric','haldi'), ('ginger','adrak'), ('garlic','lahsun'), ('black pepper','kali mirch'),
 ('chili pepper','chilli'), ('chili pepper','mirch'), ('cinnamon','dalchini'), ('clove','laung'),
 ('tomato','tamatar'), ('onion','pyaz'), ('grape','angur'), ('tea','chai'),
 ('cocoa','cacao'), ('cocoa','chocolate'), ('soybean','soya')
) AS v(n, s) ON v.n = f.name;

INSERT INTO chemical (name, cas_number) VALUES
 ('curcumin','458-37-7'), ('ar-turmerone','532-65-0'), ('6-gingerol','23513-14-6'),
 ('6-shogaol','555-66-8'), ('allicin','539-86-6'), ('diallyl disulfide','2179-57-9'),
 ('piperine','94-62-2'), ('capsaicin','404-86-4'), ('cinnamaldehyde','104-55-2'),
 ('eugenol','97-53-0'), ('lycopene','502-65-8'), ('beta-carotene','7235-40-7'),
 ('sulforaphane','4478-93-7'), ('quercetin','117-39-5'), ('resveratrol','501-36-0'),
 ('epigallocatechin gallate','989-51-5'), ('epicatechin','490-46-0'), ('caffeine','58-08-2'),
 ('chlorogenic acid','327-97-9'), ('theobromine','83-67-0'), ('genistein','446-72-0'),
 ('daidzein','486-66-8');

INSERT INTO gene (symbol, full_name, description) VALUES
 ('TNF','Tumor necrosis factor','Cytokine released by immune cells that drives inflammation'),
 ('IL6','Interleukin 6','Inflammatory signalling protein made by immune and other cells'),
 ('PTGS2','Prostaglandin-endoperoxide synthase 2 (COX-2)','Enzyme that makes prostaglandins during inflammation'),
 ('NFKB1','Nuclear factor kappa B subunit 1','Part of a transcription factor that switches on inflammatory genes'),
 ('SIRT1','Sirtuin 1','NAD-dependent enzyme involved in stress response and metabolism'),
 ('TRPV1','Transient receptor potential vanilloid 1','Heat- and capsaicin-sensitive ion channel in sensory neurons'),
 ('TRPA1','Transient receptor potential ankyrin 1','Ion channel in sensory neurons that senses irritants'),
 ('ADORA2A','Adenosine A2A receptor','Receptor for adenosine found in the brain and immune cells'),
 ('CYP3A4','Cytochrome P450 3A4','Liver enzyme that breaks down many drugs and chemicals'),
 ('EGFR','Epidermal growth factor receptor','Receptor that controls cell growth and division'),
 ('ESR1','Estrogen receptor alpha','Receptor that responds to estrogen'),
 ('NFE2L2','NFE2 like bZIP transcription factor 2 (NRF2)','Transcription factor that controls antioxidant defence genes');

INSERT INTO disease (name) VALUES
 ('Rheumatoid arthritis'), ('Crohn disease'), ('Type 2 diabetes'), ('Colorectal cancer'),
 ('Breast cancer'), ('Obesity'), ('Hypertension'), ('Osteoarthritis');

INSERT INTO food_chemical (food_id, chemical_id, source)
SELECT f.id, c.id, 'sample data' FROM food f JOIN chemical c ON (f.name, c.name) IN (VALUES
 ('turmeric','curcumin'), ('turmeric','ar-turmerone'),
 ('ginger','6-gingerol'), ('ginger','6-shogaol'),
 ('garlic','allicin'), ('garlic','diallyl disulfide'),
 ('black pepper','piperine'),
 ('chili pepper','capsaicin'), ('chili pepper','beta-carotene'),
 ('cinnamon','cinnamaldehyde'), ('clove','eugenol'),
 ('tomato','lycopene'), ('tomato','beta-carotene'), ('tomato','chlorogenic acid'),
 ('broccoli','sulforaphane'), ('broccoli','quercetin'), ('onion','quercetin'),
 ('grape','resveratrol'), ('grape','quercetin'), ('grape','epicatechin'),
 ('tea','epigallocatechin gallate'), ('tea','caffeine'), ('tea','epicatechin'),
 ('coffee','caffeine'), ('coffee','chlorogenic acid'),
 ('cocoa','epicatechin'), ('cocoa','theobromine'), ('cocoa','caffeine'),
 ('soybean','genistein'), ('soybean','daidzein'));

INSERT INTO chemical_gene (chemical_id, gene_id, action, source)
SELECT c.id, g.id, v.act, 'sample data' FROM (VALUES
 ('curcumin','TNF','decreases expression'), ('curcumin','IL6','decreases expression'),
 ('curcumin','PTGS2','decreases expression'), ('curcumin','NFKB1','decreases activity'),
 ('quercetin','TNF','decreases expression'), ('resveratrol','SIRT1','increases activity'),
 ('capsaicin','TRPV1','increases activity'), ('6-gingerol','TRPV1','increases activity'),
 ('cinnamaldehyde','TRPA1','increases activity'), ('caffeine','ADORA2A','decreases activity'),
 ('piperine','CYP3A4','decreases activity'), ('epigallocatechin gallate','EGFR','decreases activity'),
 ('genistein','ESR1','increases activity'), ('sulforaphane','NFE2L2','increases activity')
) AS v(chem, gene_sym, act) JOIN chemical c ON c.name = v.chem JOIN gene g ON g.symbol = v.gene_sym;

INSERT INTO gene_disease (gene_id, disease_id, source)
SELECT g.id, d.id, 'sample data' FROM gene g JOIN disease d ON (g.symbol, d.name) IN (VALUES
 ('TNF','Rheumatoid arthritis'), ('TNF','Crohn disease'), ('IL6','Rheumatoid arthritis'),
 ('PTGS2','Colorectal cancer'), ('EGFR','Colorectal cancer'), ('EGFR','Breast cancer'),
 ('ESR1','Breast cancer'));

INSERT INTO chemical_disease (chemical_id, disease_id, evidence_type, source)
SELECT c.id, d.id, 'therapeutic', 'sample data' FROM chemical c JOIN disease d ON (c.name, d.name) IN (VALUES
 ('curcumin','Rheumatoid arthritis'), ('curcumin','Colorectal cancer'),
 ('resveratrol','Type 2 diabetes'), ('sulforaphane','Colorectal cancer'));

-- Direct food-disease rows: placeholders for the phase 3 text-mining output (no PMID yet).
INSERT INTO food_disease (food_id, disease_id, association, source)
SELECT f.id, d.id, v.assoc, 'sample data (illustrative, no citation)' FROM (VALUES
 ('turmeric','Rheumatoid arthritis','positive'), ('garlic','Hypertension','positive'),
 ('tea','Obesity','positive'), ('coffee','Type 2 diabetes','positive'),
 ('ginger','Osteoarthritis','positive'), ('soybean','Breast cancer','neutral')
) AS v(fname, dname, assoc) JOIN food f ON f.name = v.fname JOIN disease d ON d.name = v.dname;
