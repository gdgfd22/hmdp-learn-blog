package com.hmdp.recommendation;

import com.hmdp.recommendation.dto.FoodPreference;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuleBasedPreferenceInterpreterTest {

    private final RuleBasedPreferenceInterpreter interpreter = new RuleBasedPreferenceInterpreter();

    @Test
    void shouldExtractBudgetDistanceAndAvoidance() {
        FoodPreference preference = interpreter
                .interpret("今天有点冷，想吃热乎的，不吃辣，人均60左右，2公里以内")
                .getPreference();

        assertEquals(Long.valueOf(60), preference.getMaxPrice());
        assertEquals(Double.valueOf(2), preference.getMaxDistanceKm());
        assertTrue(preference.getTastes().contains("热食"));
        assertTrue(preference.getTastes().contains("清淡"));
        assertTrue(preference.getAvoidIngredients().contains("辣椒"));
    }

    @Test
    void shouldExtractCuisineSceneAndBudget() {
        FoodPreference preference = interpreter
                .interpret("三个人聚餐想吃火锅，预算100元")
                .getPreference();

        assertEquals(Long.valueOf(100), preference.getMaxPrice());
        assertEquals("聚餐", preference.getScene());
        assertTrue(preference.getCuisines().contains("火锅"));
    }

    @Test
    void shouldNormalizeLactoseIntoleranceAsDairyAvoidance() {
        FoodPreference preference = interpreter.interpret("乳糖不耐受，想吃清淡早餐").getPreference();

        assertTrue(preference.getAvoidIngredients().contains("乳制品"));
        assertEquals("早餐", preference.getScene());
    }
}
