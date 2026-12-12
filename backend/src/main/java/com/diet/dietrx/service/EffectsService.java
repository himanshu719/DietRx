package com.diet.dietrx.service;

import com.diet.dietrx.dto.Dtos.EntityRef;
import com.diet.dietrx.dto.EffectsDtos.*;
import com.diet.dietrx.dto.EntityType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Builds the "health effects" view for one food: every disease it is connected to, and for each one
 * the paper evidence, the food's chemicals linked to the disease, and the food's chemical-to-gene
 * effects on genes associated with that disease. Reads the base tables directly (see V1__schema.sql).
 */
@Service
public class EffectsService {
    /** Real data gives a food thousands of chemicals and genes, so each list is capped to what a page can show. */
    private static final int PER_DISEASE = 8, MAX_DISEASES = 30, OTHER_GENES = 25;

    private final JdbcClient jdbc;

    public EffectsService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Collects what we know about one disease while the rows stream in. */
    private static final class Acc {
        final EntityRef disease;
        final List<PaperSignal> papers = new ArrayList<>();
        final List<ChemicalLink> chemicals = new ArrayList<>();
        final List<GeneEffect> genes = new ArrayList<>();
        Acc(EntityRef disease) { this.disease = disease; }
    }

    public FoodEffects forFood(String name) {
        EntityRef food = jdbc.sql("""
                SELECT f.id, f.name FROM food f
                WHERE lower(f.name) = lower(:name)
                   OR EXISTS (SELECT 1 FROM food_synonym s
                              WHERE s.food_id = f.id AND lower(s.synonym) = lower(:name))
                LIMIT 1""")
                .param("name", name)
                .query((rs, i) -> new EntityRef(EntityType.FOOD, rs.getLong("id"), rs.getString("name")))
                .optional()
                .orElseThrow(() -> new NotFoundException("Food '" + name + "' not found"));

        // A dish is analysed through its ingredients; a plain food has none and is analysed itself.
        List<EntityRef> ingredients = jdbc.sql("""
                SELECT f.id, f.name FROM food_ingredient fi JOIN food f ON f.id = fi.ingredient_id
                WHERE fi.dish_id = :food ORDER BY f.name""")
                .param("food", food.id())
                .query((rs, i) -> new EntityRef(EntityType.FOOD, rs.getLong("id"), rs.getString("name")))
                .list();
        List<Long> ids = ingredients.isEmpty() ? List.of(food.id())
                : ingredients.stream().map(EntityRef::id).toList();

        Map<Long, Acc> byDisease = new LinkedHashMap<>();

        // 1. Direct food -> disease findings from papers.
        jdbc.sql("""
                SELECT d.id AS did, d.name AS dname, fd.association, fd.pmid, fd.source,
                       f.id AS vid, f.name AS vname
                FROM food_disease fd JOIN disease d ON d.id = fd.disease_id JOIN food f ON f.id = fd.food_id
                WHERE fd.food_id IN (:ids)
                ORDER BY d.name, fd.id""")
                .param("ids", ids)
                .query((rs, i) -> {
                    acc(byDisease, rs.getLong("did"), rs.getString("dname")).papers.add(
                            new PaperSignal(rs.getString("association"), rs.getString("pmid"), rs.getString("source"), via(rs, ingredients)));
                    return 0;
                }).list();

        // Diseases to show: every disease with paper evidence, plus the MAX_DISEASES best-supported others
        // (therapeutic chemicals first, then by how many of the food's chemicals or genes point at them).
        List<Long> dids = new ArrayList<>(byDisease.keySet());
        dids.addAll(jdbc.sql("""
                SELECT did FROM (
                  SELECT cd.disease_id AS did,
                         1000 * max((cd.evidence_type = 'therapeutic')::int) + count(DISTINCT fc.chemical_id) AS score
                  FROM food_chemical fc JOIN chemical_disease cd ON cd.chemical_id = fc.chemical_id
                  WHERE fc.food_id IN (:ids) GROUP BY cd.disease_id
                  UNION ALL
                  SELECT gd.disease_id, count(DISTINCT cg.gene_id)
                  FROM food_chemical fc JOIN chemical_gene cg ON cg.chemical_id = fc.chemical_id
                       JOIN gene_disease gd ON gd.gene_id = cg.gene_id
                  WHERE fc.food_id IN (:ids) GROUP BY gd.disease_id) s
                GROUP BY did ORDER BY sum(score) DESC, did LIMIT :maxd""")
                .param("ids", ids).param("maxd", MAX_DISEASES).query(Long.class).list());

        if (!dids.isEmpty()) {
        // 2. Chemicals in the food linked to a disease: the first PER_DISEASE per disease, therapeutic first.
        jdbc.sql("""
                SELECT * FROM (
                  SELECT d.id AS did, d.name AS dname, c.id AS cid, c.name AS cname, cd.evidence_type, cd.source,
                         fc.food_id AS vid, f.name AS vname,
                         ROW_NUMBER() OVER (PARTITION BY d.id
                                            ORDER BY (cd.evidence_type = 'therapeutic') DESC, c.name) AS rn
                  FROM food_chemical fc
                  JOIN food f ON f.id = fc.food_id
                  JOIN chemical_disease cd ON cd.chemical_id = fc.chemical_id
                  JOIN chemical c ON c.id = fc.chemical_id
                  JOIN disease d ON d.id = cd.disease_id
                  WHERE fc.food_id IN (:ids) AND d.id IN (:dids)) x
                WHERE rn <= :per
                ORDER BY dname, cname, evidence_type""")
                .param("ids", ids).param("dids", dids).param("per", PER_DISEASE)
                .query((rs, i) -> {
                    acc(byDisease, rs.getLong("did"), rs.getString("dname")).chemicals.add(
                            new ChemicalLink(
                                    new EntityRef(EntityType.CHEMICAL, rs.getLong("cid"), rs.getString("cname")),
                                    rs.getString("evidence_type"), sources(rs.getString("source")), via(rs, ingredients)));
                    return 0;
                }).list();

        // 3. Gene effects of the food's chemicals on genes linked to a disease: the PER_DISEASE best-cited per disease.
        jdbc.sql("""
                SELECT * FROM (
                  SELECT c.id AS cid, c.name AS cname, g.id AS gid, g.symbol, g.full_name, cg.action, cg.source,
                         d.id AS did, d.name AS dname, gd.role, fc.food_id AS vid, f.name AS vname,
                         ROW_NUMBER() OVER (PARTITION BY d.id
                                            ORDER BY cardinality(string_to_array(cg.source, '|')) DESC,
                                                     g.symbol, c.name) AS rn
                  FROM food_chemical fc
                  JOIN food f ON f.id = fc.food_id
                  JOIN chemical c ON c.id = fc.chemical_id
                  JOIN chemical_gene cg ON cg.chemical_id = fc.chemical_id
                  JOIN gene g ON g.id = cg.gene_id
                  JOIN gene_disease gd ON gd.gene_id = g.id
                  JOIN disease d ON d.id = gd.disease_id
                  WHERE fc.food_id IN (:ids) AND d.id IN (:dids)) x
                WHERE rn <= :per
                ORDER BY dname, symbol, cname""")
                .param("ids", ids).param("dids", dids).param("per", PER_DISEASE)
                .query((rs, i) -> {
                    acc(byDisease, rs.getLong("did"), rs.getString("dname")).genes.add(geneEffect(rs, ingredients, true));
                    return 0;
                }).list();
        }

        // 4. Best-cited gene effects on genes that are not linked to any disease in the data.
        List<GeneEffect> otherGenes = jdbc.sql("""
                SELECT c.id AS cid, c.name AS cname, g.id AS gid, g.symbol, g.full_name, cg.action, cg.source,
                       fc.food_id AS vid, f.name AS vname
                FROM food_chemical fc
                JOIN food f ON f.id = fc.food_id
                JOIN chemical c ON c.id = fc.chemical_id
                JOIN chemical_gene cg ON cg.chemical_id = fc.chemical_id
                JOIN gene g ON g.id = cg.gene_id
                WHERE fc.food_id IN (:ids)
                  AND NOT EXISTS (SELECT 1 FROM gene_disease gd WHERE gd.gene_id = g.id)
                ORDER BY cardinality(string_to_array(cg.source, '|')) DESC, g.symbol, c.name
                LIMIT :other""")
                .param("ids", ids).param("other", OTHER_GENES)
                .query((rs, i) -> geneEffect(rs, ingredients, false)).list();

        List<DiseaseEffect> diseases = new ArrayList<>();
        for (Acc a : byDisease.values()) {
            diseases.add(new DiseaseEffect(a.disease, summarise(a.papers), a.papers, a.chemicals, a.genes));
        }
        diseases.sort(Comparator
                .comparingInt((DiseaseEffect d) -> -rank(d))
                .thenComparingInt(d -> -(d.chemicals().size() + d.genes().size()))
                .thenComparing(d -> d.disease().name()));
        long totalDiseases = jdbc.sql("""
                SELECT count(*) FROM (
                  SELECT cd.disease_id FROM food_chemical fc
                    JOIN chemical_disease cd ON cd.chemical_id = fc.chemical_id WHERE fc.food_id IN (:ids)
                  UNION
                  SELECT gd.disease_id FROM food_chemical fc
                    JOIN chemical_gene cg ON cg.chemical_id = fc.chemical_id
                    JOIN gene_disease gd ON gd.gene_id = cg.gene_id WHERE fc.food_id IN (:ids)
                  UNION
                  SELECT disease_id FROM food_disease WHERE food_id IN (:ids)) x""")
                .param("ids", ids).query(Long.class).single();
        return new FoodEffects(food, ingredients, totalDiseases, diseases, otherGenes);
    }

    // ---------------------------------------------------------------- helpers

    private static Acc acc(Map<Long, Acc> map, long id, String name) {
        return map.computeIfAbsent(id, k -> new Acc(new EntityRef(EntityType.DISEASE, id, name)));
    }

    /** One word for the paper evidence: positive, negative, neutral, mixed (positive and negative), or null. */
    static String summarise(List<PaperSignal> papers) {
        if (papers.isEmpty()) return null;
        boolean pos = papers.stream().anyMatch(p -> "positive".equals(p.association()));
        boolean neg = papers.stream().anyMatch(p -> "negative".equals(p.association()));
        if (pos && neg) return "mixed";
        if (pos) return "positive";
        if (neg) return "negative";
        return "neutral";
    }

    /** Sort order: direct paper evidence first (positive on top), then therapeutic chemicals, then the rest. */
    private static int rank(DiseaseEffect d) {
        if (d.paperAssociation() != null) {
            return switch (d.paperAssociation()) {
                case "positive" -> 6;
                case "mixed" -> 5;
                case "negative" -> 4;
                default -> 3;
            };
        }
        boolean therapeutic = d.chemicals().stream().anyMatch(c -> "therapeutic".equals(c.evidenceType()));
        return therapeutic ? 2 : 1;
    }

    /** The ingredient a row came from, or null when the page is not a dish. */
    private static EntityRef via(java.sql.ResultSet rs, List<EntityRef> ingredients) throws java.sql.SQLException {
        if (ingredients.isEmpty()) return null;
        return new EntityRef(EntityType.FOOD, rs.getLong("vid"), rs.getString("vname"));
    }

    /**
     * Plain-language increase/decrease reasoning from two curated facts: what the chemical does to the gene,
     * and whether the gene promotes or protects against the disease. Null when the gene's role is unknown.
     */
    static String reason(String gene, String action, String disease, String role) {
        if (role == null || action == null || disease == null) return null;
        boolean raises = action.toLowerCase().startsWith("increase");
        boolean lowers = action.toLowerCase().startsWith("decrease");
        if (!raises && !lowers) return null;
        boolean helps = (lowers && role.equals("promotes")) || (raises && role.equals("protects"));
        return "More intake " + (raises ? "raises " : "lowers ") + gene + " activity. " + gene + " "
                + (role.equals("promotes") ? "promotes " : "protects against ") + disease + ", so this may "
                + (helps ? "reduce" : "increase") + " it. Less intake means this effect is weaker or absent. "
                + "This follows from curated links, not from a clinical trial.";
    }

    /** A source cell can hold several PubMed ids joined by '|'. */
    private static List<String> sources(String source) {
        if (source == null || source.isBlank()) return List.of();
        return Arrays.stream(source.split("\\|")).map(String::trim).filter(x -> !x.isEmpty()).toList();
    }

    private static GeneEffect geneEffect(java.sql.ResultSet rs, List<EntityRef> ingredients, boolean withDisease)
            throws java.sql.SQLException {
        String reason = withDisease
                ? reason(rs.getString("symbol"), rs.getString("action"), rs.getString("dname"), rs.getString("role"))
                : null;
        return new GeneEffect(
                new EntityRef(EntityType.CHEMICAL, rs.getLong("cid"), rs.getString("cname")),
                new EntityRef(EntityType.GENE, rs.getLong("gid"), rs.getString("symbol")),
                rs.getString("full_name"), rs.getString("action"), sources(rs.getString("source")),
                via(rs, ingredients), reason);
    }
}
