package com.diet.dietrx.control;

import com.diet.dietrx.dto.Dtos.EntityRef;
import com.diet.dietrx.dto.EntityType;
import com.diet.dietrx.service.GraphService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class SearchController {
    private final GraphService service;

    public SearchController(GraphService service) {
        this.service = service;
    }

    /** GET /api/v1/search?q=tur&type=FOOD  (type is optional). Powers the autocomplete box. */
    @GetMapping("/search")
    public List<EntityRef> search(@RequestParam String q,
                                  @RequestParam(required = false) EntityType type,
                                  @RequestParam(defaultValue = "10") int limit) {
        return service.search(q, type, limit);
    }

    /** GET /api/v1/stats -> {"FOOD":60,"CHEMICAL":22,...} for the home page. */
    @GetMapping("/stats")
    public Map<EntityType, Long> stats() {
        return service.stats();
    }
}
