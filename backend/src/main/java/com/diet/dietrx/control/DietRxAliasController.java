package com.diet.dietrx.control;

import com.diet.dietrx.dto.Dtos.*;
import com.diet.dietrx.dto.EntityType;
import com.diet.dietrx.service.GraphService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Paths named like the Foodoscope DietRxDB endpoints, as thin wrappers over the generic API.
 * What each one returns is an interpretation of its name; compare with the Foodoscope Playground.
 * Not covered yet: all-details, all-details/{association}, food-interactions,
 * chemical-lexicon, disease/ctd_disease, disease/diseaselexicon.
 */
@RestController
@RequestMapping("/api/v1/dietrx")
public class DietRxAliasController {
    private static final int ALL = 100;
    private final GraphService service;

    public DietRxAliasController(GraphService service) {
        this.service = service;
    }

    @GetMapping("/food/{foodName}")
    public EntityDetail food(@PathVariable String foodName) {
        return service.detail(EntityType.FOOD, foodName);
    }

    @GetMapping("/chemical-details/{foodName}")
    public PageResponse<Relation> chemicals(@PathVariable String foodName) {
        return service.related(EntityType.FOOD, foodName, EntityType.CHEMICAL, 0, ALL);
    }

    @GetMapping("/gene-source/{foodName}")
    public PageResponse<Relation> genes(@PathVariable String foodName) {
        return service.related(EntityType.FOOD, foodName, EntityType.GENE, 0, ALL);
    }

    @GetMapping("/disease-chemicals/{foodName}")
    public PageResponse<Relation> diseases(@PathVariable String foodName) {
        return service.related(EntityType.FOOD, foodName, EntityType.DISEASE, 0, ALL);
    }

    @GetMapping("/publication/{foodName}")
    public List<Evidence> publication(@PathVariable String foodName) {
        return service.evidence(EntityType.FOOD, foodName);
    }

    @GetMapping("/disease/{diseaseName}")
    public EntityDetail disease(@PathVariable String diseaseName) {
        return service.detail(EntityType.DISEASE, diseaseName);
    }

    @GetMapping("/disease/publicationsDisease/{diseaseName}")
    public List<Evidence> diseasePublications(@PathVariable String diseaseName) {
        return service.evidence(EntityType.DISEASE, diseaseName);
    }
}
