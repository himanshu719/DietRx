package com.diet.dietrx.importer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Loads data/foods.csv (name,category,scientific_name,synonyms,foodb_id) on startup.
 * Safe to run repeatedly: foods are upserted by name, synonyms are added if missing.
 * Set app.import.foods-csv= (empty) to turn it off.
 */
@Component
public class FoodCsvImporter implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(FoodCsvImporter.class);

    private final JdbcClient jdbc;
    private final String path;

    public FoodCsvImporter(JdbcClient jdbc, @Value("${app.import.foods-csv:}") String path) {
        this.jdbc = jdbc;
        this.path = path;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (path == null || path.isBlank()) return;
        Path file = Path.of(path);
        if (!Files.exists(file)) {
            log.warn("Foods CSV {} not found, skipping import", file.toAbsolutePath());
            return;
        }
        List<String> lines = Files.readAllLines(file);
        int count = 0;
        for (String line : lines.stream().skip(1).filter(l -> !l.isBlank()).toList()) {
            String[] c = line.split(",", -1);
            String name = c[0].trim().toLowerCase();
            if (name.isEmpty()) continue;

            Long id = jdbc.sql("""
                    INSERT INTO food (name, category, scientific_name, foodb_id)
                    VALUES (:name, :category, :sci, :foodb)
                    ON CONFLICT (name) DO UPDATE SET
                        category = EXCLUDED.category,
                        scientific_name = EXCLUDED.scientific_name,
                        foodb_id = COALESCE(EXCLUDED.foodb_id, food.foodb_id)
                    RETURNING id""")
                    .param("name", name)
                    .param("category", blankToNull(col(c, 1)))
                    .param("sci", blankToNull(col(c, 2)))
                    .param("foodb", blankToNull(col(c, 4)))
                    .query(Long.class).single();

            for (String syn : col(c, 3).split(";")) {
                if (syn.isBlank()) continue;
                jdbc.sql("""
                        INSERT INTO food_synonym (food_id, synonym) VALUES (:id, :syn)
                        ON CONFLICT DO NOTHING""")
                        .param("id", id).param("syn", syn.trim().toLowerCase()).update();
            }
            count++;
        }
        log.info("Imported {} foods from {}", count, file);
    }

    private static String col(String[] c, int i) { return i < c.length ? c[i].trim() : ""; }
    private static String blankToNull(String s) { return s.isEmpty() ? null : s; }
}
