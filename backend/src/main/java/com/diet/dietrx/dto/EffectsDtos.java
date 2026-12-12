package com.diet.dietrx.dto;

import com.diet.dietrx.dto.Dtos.EntityRef;

import java.util.List;

/** JSON contract for GET /api/v1/foods/{name}/effects. viaFood is the ingredient when the food is a dish. */
public final class EffectsDtos {
    private EffectsDtos() {}

    /** A chemical acting on a gene. reason is a plain-language increase/decrease sentence, or null if the gene's role is unknown. */
    public record GeneEffect(EntityRef chemical, EntityRef gene, String geneFullName, String action,
                             List<String> sources, EntityRef viaFood, String reason) {}

    public record ChemicalLink(EntityRef chemical, String evidenceType, List<String> sources, EntityRef viaFood) {}

    public record PaperSignal(String association, String pmid, String source, EntityRef viaFood) {}

    public record DiseaseEffect(EntityRef disease, String paperAssociation, List<PaperSignal> papers,
                                List<ChemicalLink> chemicals, List<GeneEffect> genes) {}

    /** totalDiseases counts all linked diseases; diseases holds only the top ones. ingredients is empty for a plain food and lists the ingredient foods for a dish. */
    public record FoodEffects(EntityRef food, List<EntityRef> ingredients, long totalDiseases,
                              List<DiseaseEffect> diseases, List<GeneEffect> otherGenes) {}
}
