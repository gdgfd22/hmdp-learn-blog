package com.hmdp.recommendation.campus;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hmdp.recommendation.campus.dto.CampusStall;
import com.hmdp.recommendation.campus.graph.CampusFoodKnowledgeGraph;
import com.hmdp.recommendation.campus.graph.CampusGraphFilterResult;
import com.hmdp.recommendation.campus.graph.Neo4jCampusGraphGateway;
import com.hmdp.recommendation.dto.FoodPreference;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CampusFoodKnowledgeGraphTest {

    private final InMemoryCampusCatalogRepository repository =
            new InMemoryCampusCatalogRepository(new ObjectMapper(), "示例大学");
    private final CampusFoodKnowledgeGraph graph = new CampusFoodKnowledgeGraph(
            new Neo4jCampusGraphGateway(false, "bolt://127.0.0.1:7687", "neo4j", "unused"));

    @Test
    void shouldTraverseSeafoodConceptAndRemoveRelatedDishes() {
        FoodPreference preference = new FoodPreference()
                .setAvoidIngredients(Collections.singletonList("海鲜"));

        CampusGraphFilterResult result = graph.filter(repository.findStalls("示例大学"), preference);
        List<Long> eligibleIds = dishIds(result.getEligibleStalls());

        assertEquals(Integer.valueOf(24), result.getInputDishCount());
        assertFalse(eligibleIds.contains(1007L));
        assertFalse(eligibleIds.contains(1016L));
        assertTrue(result.getExcludedDishReasons().get(1007L).contains("海鲜"));
        assertEquals("IN_MEMORY_GRAPH", result.getExecutionMode());
        assertEquals(Integer.valueOf(6), result.getStats().getStallCount());
    }

    @Test
    void shouldApplyBudgetAndAllergenConstraintsTogether() {
        FoodPreference preference = new FoodPreference().setMaxPrice(15L)
                .setAvoidIngredients(Collections.singletonList("花生"));

        CampusGraphFilterResult result = graph.filter(repository.findStalls("示例大学"), preference);
        List<Long> eligibleIds = dishIds(result.getEligibleStalls());

        assertFalse(eligibleIds.contains(1008L));
        assertFalse(eligibleIds.contains(1012L));
        result.getEligibleStalls().forEach(stall -> stall.getDishes()
                .forEach(dish -> assertTrue(dish.getPrice() <= 15L)));
    }

    private List<Long> dishIds(List<CampusStall> stalls) {
        java.util.ArrayList<Long> ids = new java.util.ArrayList<>();
        stalls.forEach(stall -> stall.getDishes().forEach(dish -> ids.add(dish.getId())));
        return ids;
    }
}
