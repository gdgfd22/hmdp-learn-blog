package com.hmdp.recommendation.campus;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hmdp.recommendation.campus.dto.CampusDemoDataset;
import com.hmdp.recommendation.campus.dto.CampusDish;
import com.hmdp.recommendation.campus.dto.CampusStall;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CampusDemoDatasetTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void catalogShouldContainConsistentGraphReadyDemoData() throws Exception {
        CampusDemoDataset dataset = objectMapper.readValue(resource("demo/campus-food-catalog.json"), CampusDemoDataset.class);
        Set<Long> dishIds = new HashSet<>();

        assertEquals(6, dataset.getStalls().size());
        for (CampusStall stall : dataset.getStalls()) {
            assertTrue(stall.isSimulated());
            assertNotNull(stall.getSourceType());
            assertTrue(stall.getConfidence() > 0 && stall.getConfidence() <= 1);
            for (CampusDish dish : stall.getDishes()) {
                assertTrue(dishIds.add(dish.getId()), "菜品ID重复: " + dish.getId());
                assertFalse(dish.getIngredients().isEmpty(), "菜品缺少食材: " + dish.getName());
                assertNotNull(dish.getUpdatedAt());
            }
        }
        assertEquals(24, dishIds.size());
    }

    @Test
    void dedupAndEvaluationFilesShouldReferenceCatalogDishes() throws Exception {
        CampusDemoDataset dataset = objectMapper.readValue(resource("demo/campus-food-catalog.json"), CampusDemoDataset.class);
        Set<Long> dishIds = new HashSet<>();
        dataset.getStalls().forEach(stall -> stall.getDishes().forEach(dish -> dishIds.add(dish.getId())));

        JsonNode dedup = objectMapper.readTree(resource("demo/campus-food-dedup-candidates.json"));
        dedup.get("groups").forEach(group -> assertTrue(dishIds.contains(group.get("canonicalDishId").asLong())));

        JsonNode evaluation = objectMapper.readTree(resource("demo/campus-food-evaluation-cases.json"));
        assertEquals(8, evaluation.get("cases").size());
        evaluation.get("cases").forEach(testCase -> {
            testCase.get("expectedIncludedDishIds").forEach(id -> assertTrue(dishIds.contains(id.asLong())));
            testCase.get("expectedExcludedDishIds").forEach(id -> assertTrue(dishIds.contains(id.asLong())));
        });
    }

    private InputStream resource(String path) {
        InputStream stream = getClass().getClassLoader().getResourceAsStream(path);
        assertNotNull(stream, "找不到测试资源: " + path);
        return stream;
    }
}
