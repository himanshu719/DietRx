package com.diet.dietrx.control;

import com.diet.dietrx.dto.EffectsDtos.FoodEffects;
import com.diet.dietrx.service.EffectsService;
import org.springframework.web.bind.annotation.*;

/** GET /api/v1/foods/turmeric/effects : diseases, chemicals and gene effects for one food. */
@RestController
@RequestMapping("/api/v1/foods")
public class EffectsController {
    private final EffectsService service;

    public EffectsController(EffectsService service) {
        this.service = service;
    }

    @GetMapping("/{name}/effects")
    public FoodEffects effects(@PathVariable String name) {
        return service.forFood(name);
    }
}
