package com.diet.dietrx.control;

import com.diet.dietrx.dto.Dtos.*;
import com.diet.dietrx.dto.EntityType;
import com.diet.dietrx.service.GraphService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * One controller for all four entity types.
 * {type} is foods | chemicals | genes | diseases (see EntityTypeConverter).
 */
@RestController
@RequestMapping("/api/v1/{type}")
public class EntityController {
    private final GraphService service;

    public EntityController(GraphService service) {
        this.service = service;
    }

    /** GET /api/v1/foods?page=0&size=24 */
    @GetMapping
    public PageResponse<EntityRef> browse(@PathVariable EntityType type,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "24") int size) {
        return service.browse(type, page, size);
    }

    /** GET /api/v1/foods/turmeric */
    @GetMapping("/{name}")
    public EntityDetail detail(@PathVariable EntityType type, @PathVariable String name) {
        return service.detail(type, name);
    }

    /** GET /api/v1/foods/turmeric/related?to=CHEMICAL&page=0&size=20 */
    @GetMapping("/{name}/related")
    public PageResponse<Relation> related(@PathVariable EntityType type, @PathVariable String name,
                                          @RequestParam EntityType to,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "20") int size) {
        return service.related(type, name, to, page, size);
    }

    /** GET /api/v1/foods/turmeric/graph?depth=2 */
    @GetMapping("/{name}/graph")
    public Graph graph(@PathVariable EntityType type, @PathVariable String name,
                       @RequestParam(defaultValue = "2") int depth) {
        return service.graph(type, name, depth);
    }

    /** GET /api/v1/foods/turmeric/publications  (foods and diseases only) */
    @GetMapping("/{name}/publications")
    public List<Evidence> publications(@PathVariable EntityType type, @PathVariable String name) {
        return service.evidence(type, name);
    }
}
