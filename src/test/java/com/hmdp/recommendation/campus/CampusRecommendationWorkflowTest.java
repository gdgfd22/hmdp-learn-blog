package com.hmdp.recommendation.campus;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hmdp.recommendation.campus.dto.CampusWorkflowResult;
import com.hmdp.recommendation.campus.graph.CampusFoodKnowledgeGraph;
import com.hmdp.recommendation.campus.graph.Neo4jCampusGraphGateway;
import com.hmdp.recommendation.campus.workflow.CampusRecommendationWorkflow;
import com.hmdp.recommendation.dto.FoodPreference;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CampusRecommendationWorkflowTest {

    @Test
    void shouldExposeDeterministicRecommendationTrace() {
        InMemoryCampusCatalogRepository repository =
                new InMemoryCampusCatalogRepository(new ObjectMapper(), "示例大学");
        CampusFoodKnowledgeGraph graph = new CampusFoodKnowledgeGraph(
                new Neo4jCampusGraphGateway(false, "bolt://127.0.0.1:7687", "neo4j", "unused"));
        CampusRecommendationWorkflow workflow = new CampusRecommendationWorkflow(repository, graph);
        FoodPreference preference = new FoodPreference().setMaxPrice(20L)
                .setAvoidIngredients(Collections.singletonList("辣椒"));

        CampusWorkflowResult result = workflow.execute("示例大学", "不吃辣，人均20", preference, 4);

        assertFalse(result.getRecommendations().isEmpty());
        assertEquals(4, result.getTrace().size());
        assertEquals("load_catalog", result.getTrace().get(0).getNode());
        assertEquals("graph_safety_filter", result.getTrace().get(1).getNode());
        assertTrue(result.getExecutionMode().contains("LANGGRAPH4J_1_8_20"));
        assertTrue(result.getTrace().stream().allMatch(step -> "COMPLETED".equals(step.getStatus())));
        assertFalse(result.isClarificationRequired());
    }
}
