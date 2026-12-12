package com.diet.dietrx.dto;

import java.util.List;
import java.util.Map;

/** The JSON contract with the frontend. Every response is built from these. */
public final class Dtos {
    private Dtos() {}

    /** A reference to any entity: used in search results and as either end of a relation. */
    public record EntityRef(EntityType type, Long id, String name) {}

    /** One link, e.g. turmeric -> curcumin ("contains") or curcumin -> TNF ("decreases expression"). */
    public record Relation(EntityRef from, EntityRef to, String relation,
                           String evidenceType, List<String> sources) {}

    public record PageResponse<T>(List<T> items, int page, int size, long total) {}

    /** Detail page header; relatedCounts fills the tab labels without loading the rows. */
    public record EntityDetail(EntityRef entity, String description, List<String> synonyms,
                               Map<EntityType, Long> relatedCounts) {}

    public record GraphNode(String id, String label, EntityType type) {}
    public record GraphEdge(String source, String target, String label) {}
    public record Graph(List<GraphNode> nodes, List<GraphEdge> edges) {}

    /** Direct food-disease evidence (phase 3). pmid is null for sample rows. */
    public record Evidence(EntityRef food, EntityRef disease, String association, String pmid,
                           String title, String journal, Integer year, String sentence, String source) {}
}
