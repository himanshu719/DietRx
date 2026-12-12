package com.diet.dietrx.config;

import com.diet.dietrx.dto.EntityType;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/** Lets URLs say "foods" or "FOOD": both map to EntityType.FOOD. */
@Component
public class EntityTypeConverter implements Converter<String, EntityType> {
    @Override
    public EntityType convert(String source) {
        return switch (source.trim().toLowerCase()) {
            case "food", "foods" -> EntityType.FOOD;
            case "chemical", "chemicals" -> EntityType.CHEMICAL;
            case "gene", "genes" -> EntityType.GENE;
            case "disease", "diseases" -> EntityType.DISEASE;
            default -> throw new IllegalArgumentException("Unknown type '" + source
                    + "'. Use foods, chemicals, genes or diseases.");
        };
    }
}
