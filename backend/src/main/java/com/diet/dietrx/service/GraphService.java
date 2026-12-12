package com.diet.dietrx.service;

import com.diet.dietrx.dto.Dtos.*;
import com.diet.dietrx.dto.EntityType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * All reads go through three SQL views (see V2__views.sql):
 *   v_entity  - every entity
 *   v_search  - every name an entity can be found by
 *   v_edge    - every relationship, in both directions
 */
@Service
public class GraphService {
    private static final int MAX_GRAPH_NODES = 60;
    private static final int MAX_NEIGHBOURS = 12;

    private final JdbcClient jdbc;

    public GraphService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private record Resolved(EntityRef ref, String description) {}

    // ---------------------------------------------------------------- search / browse / stats

    public List<EntityRef> search(String q, EntityType type, int limit) {
        String term = q == null ? "" : q.trim();
        if (term.isEmpty()) return List.of();
        String typeFilter = type == null ? "" : "AND type = :type";
        var spec = jdbc.sql("""
                SELECT type, id, name FROM v_search
                WHERE alias ILIKE :like %s
                GROUP BY type, id, name
                ORDER BY MIN(CASE WHEN alias ILIKE :prefix THEN 0 ELSE 1 END), name
                LIMIT :limit
                """.formatted(typeFilter))
                .param("like", "%" + escapeLike(term) + "%")
                .param("prefix", escapeLike(term) + "%")
                .param("limit", Math.min(Math.max(limit, 1), 50));
        if (type != null) spec = spec.param("type", type.name());
        return spec.query((rs, i) -> new EntityRef(
                EntityType.valueOf(rs.getString("type")), rs.getLong("id"), rs.getString("name"))).list();
    }

    public PageResponse<EntityRef> browse(EntityType type, int page, int size) {
        int sz = clampSize(size), pg = Math.max(page, 0);
        long total = jdbc.sql("SELECT COUNT(*) FROM v_entity WHERE type = :type")
                .param("type", type.name()).query(Long.class).single();
        List<EntityRef> items = jdbc.sql("""
                SELECT id, name FROM v_entity WHERE type = :type
                ORDER BY name LIMIT :limit OFFSET :offset""")
                .param("type", type.name()).param("limit", sz).param("offset", pg * sz)
                .query((rs, i) -> new EntityRef(type, rs.getLong("id"), rs.getString("name"))).list();
        return new PageResponse<>(items, pg, sz, total);
    }

    public Map<EntityType, Long> stats() {
        Map<EntityType, Long> out = new EnumMap<>(EntityType.class);
        for (EntityType t : EntityType.values()) out.put(t, 0L);
        jdbc.sql("SELECT type, COUNT(*) AS n FROM v_entity GROUP BY type")
                .query((rs, i) -> Map.entry(EntityType.valueOf(rs.getString("type")), rs.getLong("n")))
                .list().forEach(e -> out.put(e.getKey(), e.getValue()));
        return out;
    }

    // ---------------------------------------------------------------- detail / related

    public EntityDetail detail(EntityType type, String name) {
        Resolved r = resolve(type, name);
        List<String> synonyms = jdbc.sql("""
                SELECT DISTINCT alias FROM v_search
                WHERE type = :type AND id = :id AND lower(alias) <> lower(:name)
                ORDER BY alias""")
                .param("type", type.name()).param("id", r.ref().id()).param("name", r.ref().name())
                .query(String.class).list();

        Map<EntityType, Long> counts = new EnumMap<>(EntityType.class);
        jdbc.sql("""
                SELECT tt, COUNT(DISTINCT tid) AS n FROM v_edge
                WHERE ft = :type AND fid = :id GROUP BY tt""")
                .param("type", type.name()).param("id", r.ref().id())
                .query((rs, i) -> Map.entry(EntityType.valueOf(rs.getString("tt")), rs.getLong("n")))
                .list().forEach(e -> counts.put(e.getKey(), e.getValue()));

        return new EntityDetail(r.ref(), r.description(), synonyms, counts);
    }

    public PageResponse<Relation> related(EntityType type, String name, EntityType to, int page, int size) {
        Resolved r = resolve(type, name);
        int sz = clampSize(size), pg = Math.max(page, 0);

        long total = jdbc.sql("""
                SELECT COUNT(*) FROM (
                  SELECT 1 FROM v_edge WHERE ft = :ft AND fid = :fid AND tt = :tt
                  GROUP BY tid, relation, evidence_type) x""")
                .param("ft", type.name()).param("fid", r.ref().id()).param("tt", to.name())
                .query(Long.class).single();

        List<Relation> items = jdbc.sql("""
                SELECT tid, tname, relation, evidence_type, string_agg(DISTINCT source, '|') AS sources
                FROM v_edge WHERE ft = :ft AND fid = :fid AND tt = :tt
                GROUP BY tid, tname, relation, evidence_type
                ORDER BY tname, relation
                LIMIT :limit OFFSET :offset""")
                .param("ft", type.name()).param("fid", r.ref().id()).param("tt", to.name())
                .param("limit", sz).param("offset", pg * sz)
                .query((rs, i) -> new Relation(
                        r.ref(),
                        new EntityRef(to, rs.getLong("tid"), rs.getString("tname")),
                        rs.getString("relation"),
                        rs.getString("evidence_type"),
                        splitSources(rs.getString("sources"))))
                .list();
        return new PageResponse<>(items, pg, sz, total);
    }

    // ---------------------------------------------------------------- phase 3 evidence

    public List<Evidence> evidence(EntityType type, String name) {
        if (type != EntityType.FOOD && type != EntityType.DISEASE) {
            throw new BadRequestException("Publications are available for foods and diseases only");
        }
        Resolved r = resolve(type, name);
        String column = type == EntityType.FOOD ? "fd.food_id" : "fd.disease_id";
        return jdbc.sql("""
                SELECT f.id AS fid, f.name AS fname, d.id AS did, d.name AS dname,
                       fd.association, fd.pmid, p.title, p.journal, p.year, fd.sentence, fd.source
                FROM food_disease fd
                JOIN food f ON f.id = fd.food_id
                JOIN disease d ON d.id = fd.disease_id
                LEFT JOIN publication p ON p.pmid = fd.pmid
                WHERE %s = :id
                ORDER BY d.name, f.name
                LIMIT 200""".formatted(column))
                .param("id", r.ref().id())
                .query((rs, i) -> new Evidence(
                        new EntityRef(EntityType.FOOD, rs.getLong("fid"), rs.getString("fname")),
                        new EntityRef(EntityType.DISEASE, rs.getLong("did"), rs.getString("dname")),
                        rs.getString("association"), rs.getString("pmid"), rs.getString("title"),
                        rs.getString("journal"), rs.getObject("year", Integer.class),
                        rs.getString("sentence"), rs.getString("source")))
                .list();
    }

    // ---------------------------------------------------------------- graph

    private record Neighbour(EntityType type, long id, String name, String relation) {}

    /** Breadth-first walk over curated edges (inferred ones are skipped to avoid clutter). */
    public Graph graph(EntityType type, String name, int depth) {
        Resolved root = resolve(type, name);
        int maxDepth = Math.min(Math.max(depth, 1), 3);

        Map<String, GraphNode> nodes = new LinkedHashMap<>();
        Set<String> edgeKeys = new HashSet<>();
        List<GraphEdge> edges = new ArrayList<>();

        String rootId = nodeId(type, root.ref().id());
        nodes.put(rootId, new GraphNode(rootId, root.ref().name(), type));
        List<EntityRef> frontier = List.of(root.ref());

        for (int level = 0; level < maxDepth; level++) {
            List<EntityRef> next = new ArrayList<>();
            for (EntityRef cur : frontier) {
                String curId = nodeId(cur.type(), cur.id());
                List<Neighbour> neighbours = jdbc.sql("""
                        SELECT tt, tid, tname, MIN(relation) AS relation FROM v_edge
                        WHERE ft = :ft AND fid = :fid AND evidence_type <> 'inferred'
                        GROUP BY tt, tid, tname
                        ORDER BY tname LIMIT :limit""")
                        .param("ft", cur.type().name()).param("fid", cur.id()).param("limit", MAX_NEIGHBOURS)
                        .query((rs, i) -> new Neighbour(EntityType.valueOf(rs.getString("tt")),
                                rs.getLong("tid"), rs.getString("tname"), rs.getString("relation")))
                        .list();
                for (Neighbour n : neighbours) {
                    String nid = nodeId(n.type(), n.id());
                    if (!nodes.containsKey(nid)) {
                        if (nodes.size() >= MAX_GRAPH_NODES) continue;
                        nodes.put(nid, new GraphNode(nid, n.name(), n.type()));
                        next.add(new EntityRef(n.type(), n.id(), n.name()));
                    }
                    String key = curId.compareTo(nid) < 0 ? curId + "|" + nid : nid + "|" + curId;
                    if (edgeKeys.add(key)) edges.add(new GraphEdge(curId, nid, n.relation()));
                }
            }
            frontier = next;
        }
        return new Graph(new ArrayList<>(nodes.values()), edges);
    }

    // ---------------------------------------------------------------- helpers

    private Resolved resolve(EntityType type, String name) {
        return jdbc.sql("""
                SELECT e.id, e.name, e.description FROM v_entity e
                WHERE e.type = :type AND (
                      lower(e.name) = lower(:name)
                   OR EXISTS (SELECT 1 FROM v_search s
                              WHERE s.type = e.type AND s.id = e.id AND lower(s.alias) = lower(:name)))
                LIMIT 1""")
                .param("type", type.name()).param("name", name)
                .query((rs, i) -> new Resolved(
                        new EntityRef(type, rs.getLong("id"), rs.getString("name")),
                        rs.getString("description")))
                .optional()
                .orElseThrow(() -> new NotFoundException(label(type) + " '" + name + "' not found"));
    }

    private static String nodeId(EntityType type, long id) { return type.name() + ":" + id; }

    private static String label(EntityType t) {
        return t.name().charAt(0) + t.name().substring(1).toLowerCase();
    }

    private static int clampSize(int size) { return Math.min(Math.max(size, 1), 100); }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static List<String> splitSources(String joined) {
        return joined == null || joined.isBlank() ? List.of() : List.of(joined.split("\\|"));
    }
}
