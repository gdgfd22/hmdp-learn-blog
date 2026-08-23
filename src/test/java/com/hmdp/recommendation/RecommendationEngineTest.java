package com.hmdp.recommendation;

import com.hmdp.entity.Shop;
import com.hmdp.recommendation.dto.FoodPreference;
import com.hmdp.recommendation.dto.ShopRecommendation;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecommendationEngineTest {

    private final RecommendationEngine engine = new RecommendationEngine();

    @Test
    void shouldRankMatchingAffordableShopFirst() {
        Shop hotpot = shop(1L, "校园小火锅", 55L, 46, 1800);
        Shop cafe = shop(2L, "转角咖啡馆", 42L, 48, 2500);
        FoodPreference preference = new FoodPreference()
                .setCuisines(Collections.singletonList("火锅"))
                .setMaxPrice(60L)
                .setScene("聚餐");

        List<ShopRecommendation> results = engine.rank(Arrays.asList(cafe, hotpot), preference, null, null, 2);

        assertEquals(2, results.size());
        assertEquals(Long.valueOf(1), results.get(0).getShop().getId());
        assertTrue(results.get(0).getReason().contains("预算内"));
    }

    @Test
    void shouldExcludeShopFarBeyondBudget() {
        Shop affordable = shop(1L, "学生食堂", 25L, 42, 800);
        Shop luxury = shop(2L, "高端料理", 220L, 49, 5000);
        FoodPreference preference = new FoodPreference().setMaxPrice(60L);

        List<ShopRecommendation> results = engine.rank(Arrays.asList(luxury, affordable), preference, null, null, 5);

        assertEquals(1, results.size());
        assertEquals(Long.valueOf(1), results.get(0).getShop().getId());
    }

    private Shop shop(Long id, String name, Long avgPrice, Integer score, Integer sold) {
        return new Shop()
                .setId(id)
                .setName(name)
                .setAddress("大学城生活区")
                .setArea("校门周边")
                .setAvgPrice(avgPrice)
                .setScore(score)
                .setSold(sold);
    }
}
