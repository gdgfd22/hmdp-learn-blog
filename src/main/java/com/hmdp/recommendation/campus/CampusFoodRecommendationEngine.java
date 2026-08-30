package com.hmdp.recommendation.campus;

import cn.hutool.core.util.StrUtil;
import com.hmdp.recommendation.campus.dto.CampusDish;
import com.hmdp.recommendation.campus.dto.CampusFoodRecommendation;
import com.hmdp.recommendation.campus.dto.CampusStall;
import com.hmdp.recommendation.dto.FoodPreference;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public class CampusFoodRecommendationEngine {

    public List<CampusFoodRecommendation> rank(List<CampusStall> stalls, String query,
                                                FoodPreference preference, int limit) {
        if (stalls == null || stalls.isEmpty()) return Collections.emptyList();
        FoodPreference safePreference = preference == null ? new FoodPreference() : preference;
        List<CampusFoodRecommendation> results = new ArrayList<>();
        for (CampusStall stall : stalls) {
            CampusFoodRecommendation recommendation = score(stall, query, safePreference);
            if (recommendation != null) results.add(recommendation);
        }
        results.sort(Comparator.comparing(CampusFoodRecommendation::getMatchScore).reversed());
        return results.subList(0, Math.min(Math.max(limit, 1), results.size()));
    }

    private CampusFoodRecommendation score(CampusStall stall, String query, FoodPreference preference) {
        List<CampusDish> eligibleDishes = stall.getDishes().stream()
                .filter(CampusDish::isAvailable)
                .filter(dish -> withinBudget(dish, preference.getMaxPrice()))
                .filter(dish -> !containsAvoided(dish, preference.getAvoidIngredients()))
                .collect(Collectors.toList());
        if (eligibleDishes.isEmpty()) return null;

        Set<String> corpusTags = new LinkedHashSet<>(stall.getTags());
        eligibleDishes.forEach(dish -> corpusTags.addAll(dish.getTags()));
        List<String> matched = new ArrayList<>();
        double score = value(stall.getConfidence()) * 35.0 + 20.0;
        score += matchPreferences(preference.getCuisines(), corpusTags, matched, 15.0);
        score += matchPreferences(preference.getTastes(), corpusTags, matched, 12.0);

        if (StrUtil.isNotBlank(preference.getDietaryGoal())
                && containsIgnoreCase(corpusTags, preference.getDietaryGoal())) {
            score += 8.0;
            matched.add(preference.getDietaryGoal());
        }
        if (StrUtil.isNotBlank(preference.getScene()) && sceneMatches(preference.getScene(), corpusTags)) {
            score += 5.0;
            matched.add(preference.getScene());
        }
        if (queryMatches(query, stall, eligibleDishes)) score += 5.0;

        eligibleDishes.sort(Comparator.comparing(CampusDish::getPrice));
        List<CampusDish> recommendedDishes = eligibleDishes.subList(0, Math.min(3, eligibleDishes.size()));
        double finalScore = Math.min(99.9, Math.round(score * 10.0) / 10.0);
        return new CampusFoodRecommendation()
                .setStall(stall)
                .setRecommendedDishes(new ArrayList<>(recommendedDishes))
                .setMatchScore(finalScore)
                .setMatchedTags(new ArrayList<>(new LinkedHashSet<>(matched)))
                .setReason(buildReason(stall, recommendedDishes, preference, matched));
    }

    private boolean withinBudget(CampusDish dish, Long maxPrice) {
        return maxPrice == null || dish.getPrice() == null || dish.getPrice() <= maxPrice;
    }

    private boolean containsAvoided(CampusDish dish, List<String> avoided) {
        if (avoided == null || avoided.isEmpty()) return false;
        String corpus = (dish.getName() + " " + String.join(" ", dish.getAliases())
                + " " + String.join(" ", dish.getTags())
                + " " + String.join(" ", dish.getIngredients())
                + " " + String.join(" ", dish.getAllergens())).toLowerCase(Locale.ROOT);
        for (String value : avoided) {
            if (StrUtil.isBlank(value)) continue;
            String normalized = value.toLowerCase(Locale.ROOT);
            if ("辣椒".equals(normalized)) {
                if (corpus.contains("麻辣") || corpus.contains("香辣")
                        || corpus.contains("辣椒") || corpus.contains("辣味")) return true;
                continue;
            }
            if (corpus.contains(normalized)) return true;
        }
        return false;
    }

    private double matchPreferences(List<String> preferences, Set<String> tags,
                                    List<String> matched, double maxScore) {
        if (preferences == null || preferences.isEmpty()) return maxScore * 0.35;
        int count = 0;
        for (String preference : preferences) {
            if (containsIgnoreCase(tags, preference)) {
                count++;
                matched.add(preference);
            }
        }
        return maxScore * Math.min(1.0, (double) count / preferences.size());
    }

    private boolean containsIgnoreCase(Set<String> values, String target) {
        if (StrUtil.isBlank(target)) return false;
        String normalized = target.toLowerCase(Locale.ROOT);
        for (String value : values) {
            String candidate = value.toLowerCase(Locale.ROOT);
            if (candidate.contains(normalized) || normalized.contains(candidate)) return true;
        }
        return false;
    }

    private boolean sceneMatches(String scene, Set<String> tags) {
        if ("一人食".equals(scene)) return containsIgnoreCase(tags, "一人食") || containsIgnoreCase(tags, "面食");
        if ("聚餐".equals(scene)) return containsIgnoreCase(tags, "聚餐") || containsIgnoreCase(tags, "火锅");
        if ("夜宵".equals(scene)) return containsIgnoreCase(tags, "夜宵") || containsIgnoreCase(tags, "热食");
        return true;
    }

    private boolean queryMatches(String query, CampusStall stall, List<CampusDish> dishes) {
        if (StrUtil.isBlank(query)) return false;
        String normalizedQuery = query.toLowerCase(Locale.ROOT);
        StringBuilder corpus = new StringBuilder(stall.getName()).append(' ')
                .append(stall.getCanteenName()).append(' ').append(String.join(" ", stall.getTags()));
        dishes.forEach(dish -> corpus.append(' ').append(dish.getName()).append(' ')
                .append(String.join(" ", dish.getAliases())).append(' ')
                .append(String.join(" ", dish.getTags())).append(' ')
                .append(String.join(" ", dish.getIngredients())));
        for (String token : corpus.toString().toLowerCase(Locale.ROOT).split("[\\s、，,]+")) {
            if (token.length() >= 2 && normalizedQuery.contains(token)) return true;
        }
        return false;
    }

    private String buildReason(CampusStall stall, List<CampusDish> dishes,
                               FoodPreference preference, List<String> matched) {
        List<String> reasons = new ArrayList<>();
        if (!matched.isEmpty()) reasons.add("符合你的" + String.join("、", new LinkedHashSet<>(matched)) + "偏好");
        if (preference.getMaxPrice() != null) reasons.add("已筛选" + preference.getMaxPrice() + "元以内菜品");
        if (!dishes.isEmpty()) {
            reasons.add("可选" + dishes.stream().map(dish -> dish.getName() + " ¥" + dish.getPrice())
                    .collect(Collectors.joining("、")));
        }
        reasons.add("数据可信度" + Math.round(value(stall.getConfidence()) * 100) + "%");
        return String.join("，", reasons);
    }

    private double value(Double value) {
        return value == null ? 0.5 : Math.max(0, Math.min(1, value));
    }
}
