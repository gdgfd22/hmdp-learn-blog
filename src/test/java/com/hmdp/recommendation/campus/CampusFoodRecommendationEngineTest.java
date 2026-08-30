package com.hmdp.recommendation.campus;

import com.hmdp.recommendation.campus.dto.CampusDish;
import com.hmdp.recommendation.campus.dto.CampusFoodRecommendation;
import com.hmdp.recommendation.campus.dto.CampusStall;
import com.hmdp.recommendation.dto.FoodPreference;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CampusFoodRecommendationEngineTest {

    private final CampusFoodRecommendationEngine engine = new CampusFoodRecommendationEngine();

    @Test
    void shouldRecommendAffordableMatchingDishFirst() {
        CampusStall homeCooking = stall(1L, "家常套餐", 0.9,
                dish(11L, "番茄炒蛋套餐", 12L, "清淡", "家常菜"));
        CampusStall spicyPot = stall(2L, "麻辣香锅", 0.8,
                dish(21L, "麻辣香锅", 20L, "香辣", "热食"));
        FoodPreference preference = new FoodPreference()
                .setMaxPrice(15L)
                .setTastes(Collections.singletonList("清淡"));

        List<CampusFoodRecommendation> results = engine.rank(
                Arrays.asList(spicyPot, homeCooking), "想吃清淡的，人均15", preference, 3);

        assertEquals(1, results.size());
        assertEquals(Long.valueOf(1), results.get(0).getStall().getId());
        assertTrue(results.get(0).getReason().contains("15元以内"));
    }

    @Test
    void shouldRemoveSpicyDishWhenUserAvoidsChilli() {
        CampusStall mixed = new CampusStall()
                .setId(3L)
                .setName("小锅窗口")
                .setCanteenName("第二食堂")
                .setConfidence(0.8)
                .setTags(Arrays.asList("火锅", "热食"))
                .setDishes(Arrays.asList(
                        dish(31L, "麻辣小锅", 18L, "香辣"),
                        dish(32L, "番茄小锅", 18L, "不辣", "清淡")));
        FoodPreference preference = new FoodPreference()
                .setAvoidIngredients(Collections.singletonList("辣椒"));

        List<CampusFoodRecommendation> results = engine.rank(
                Collections.singletonList(mixed), "不吃辣", preference, 3);

        assertEquals(1, results.size());
        assertEquals(1, results.get(0).getRecommendedDishes().size());
        assertEquals("番茄小锅", results.get(0).getRecommendedDishes().get(0).getName());
        assertFalse(results.get(0).getRecommendedDishes().get(0).getTags().contains("香辣"));
    }

    @Test
    void shouldFilterDishByIngredientAndAllergen() {
        CampusDish safeDish = dish(41L, "原味鸡肉沙拉", 18L, "轻食", "高蛋白")
                .setIngredients(Arrays.asList("鸡胸肉", "生菜"));
        CampusDish peanutDish = dish(42L, "花生酱鸡肉沙拉", 19L, "轻食", "高蛋白")
                .setIngredients(Arrays.asList("鸡胸肉", "花生酱"))
                .setAllergens(Collections.singletonList("花生"));
        CampusStall stall = new CampusStall()
                .setId(4L)
                .setName("轻食窗口")
                .setCanteenName("第二食堂")
                .setConfidence(0.9)
                .setTags(Arrays.asList("轻食", "高蛋白"))
                .setDishes(Arrays.asList(peanutDish, safeDish));
        FoodPreference preference = new FoodPreference()
                .setAvoidIngredients(Collections.singletonList("花生"));

        List<CampusFoodRecommendation> results = engine.rank(
                Collections.singletonList(stall), "花生过敏，想吃高蛋白轻食", preference, 3);

        assertEquals(1, results.size());
        assertEquals(1, results.get(0).getRecommendedDishes().size());
        assertEquals(Long.valueOf(41), results.get(0).getRecommendedDishes().get(0).getId());
    }

    private CampusStall stall(Long id, String name, double confidence, CampusDish dish) {
        return new CampusStall()
                .setId(id)
                .setName(name)
                .setCanteenName("第一食堂")
                .setConfidence(confidence)
                .setTags(new java.util.ArrayList<>(dish.getTags()))
                .setDishes(Collections.singletonList(dish));
    }

    private CampusDish dish(Long id, String name, Long price, String... tags) {
        return new CampusDish().setId(id).setName(name).setPrice(price).setTags(Arrays.asList(tags));
    }
}
