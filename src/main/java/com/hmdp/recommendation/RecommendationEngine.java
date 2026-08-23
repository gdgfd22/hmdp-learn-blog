package com.hmdp.recommendation;

import com.hmdp.entity.Shop;
import com.hmdp.recommendation.dto.FoodPreference;
import com.hmdp.recommendation.dto.ShopRecommendation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class RecommendationEngine {

    public List<ShopRecommendation> rank(List<Shop> shops, FoodPreference preference,
                                         Double longitude, Double latitude, int limit) {
        if (shops == null || shops.isEmpty()) return Collections.emptyList();
        FoodPreference safePreference = preference == null ? new FoodPreference() : preference;
        List<ShopRecommendation> results = new ArrayList<>();
        for (Shop shop : shops) {
            ShopRecommendation recommendation = score(shop, safePreference, longitude, latitude);
            if (recommendation != null) results.add(recommendation);
        }
        results.sort(Comparator.comparing(ShopRecommendation::getMatchScore).reversed());
        return results.subList(0, Math.min(Math.max(limit, 1), results.size()));
    }

    private ShopRecommendation score(Shop shop, FoodPreference preference, Double longitude, Double latitude) {
        Set<String> shopTags = extractTags(shop);
        if (containsAvoided(shop, preference.getAvoidIngredients())) return null;

        double score = Math.min(value(shop.getScore()) / 50.0, 1.0) * 24.0;
        score += Math.min(Math.log10(value(shop.getSold()) + 1) / 5.0, 1.0) * 12.0;
        List<String> matched = new ArrayList<>();

        if (preference.getMaxPrice() != null && shop.getAvgPrice() != null) {
            double ratio = shop.getAvgPrice().doubleValue() / preference.getMaxPrice();
            if (ratio <= 1) score += 20;
            else if (ratio <= 1.25) score += 12;
            else if (ratio <= 1.5) score += 5;
            else if (ratio > 1.8) return null;
        } else {
            score += 8;
        }

        Double distance = distanceKm(latitude, longitude, shop.getY(), shop.getX());
        if (distance != null) {
            double maxDistance = preference.getMaxDistanceKm() == null ? 5.0 : preference.getMaxDistanceKm();
            if (distance > maxDistance * 1.5) return null;
            score += Math.max(0, 20 * (1 - distance / (maxDistance * 1.5)));
        } else {
            score += 8;
        }

        score += matchTags(preference.getCuisines(), shopTags, matched, 12);
        score += matchTags(preference.getTastes(), shopTags, matched, 8);
        if (preference.getScene() != null && sceneMatches(preference.getScene(), shopTags, shop.getName())) {
            score += 4;
            matched.add(preference.getScene());
        }
        if (preference.getDietaryGoal() != null && shopTags.contains("轻食")) {
            score += 4;
            matched.add(preference.getDietaryGoal());
        }

        double finalScore = Math.min(99.9, Math.round(score * 10.0) / 10.0);
        return new ShopRecommendation()
                .setShop(shop)
                .setDistanceKm(distance == null ? null : Math.round(distance * 10.0) / 10.0)
                .setMatchScore(finalScore)
                .setMatchedTags(new ArrayList<>(new LinkedHashSet<>(matched)))
                .setReason(buildReason(shop, preference, matched, distance));
    }

    private double matchTags(List<String> preferences, Set<String> shopTags, List<String> matched, double maxScore) {
        if (preferences == null || preferences.isEmpty()) return maxScore * 0.35;
        int matchCount = 0;
        for (String preference : preferences) {
            if (shopTags.contains(preference) || containsIgnoreCase(shopTags, preference)) {
                matchCount++;
                matched.add(preference);
            }
        }
        return maxScore * Math.min(1.0, (double) matchCount / preferences.size());
    }

    private Set<String> extractTags(Shop shop) {
        String text = (shop.getName() + " " + shop.getArea() + " " + shop.getAddress()).toLowerCase(Locale.ROOT);
        Set<String> tags = new LinkedHashSet<>();
        addTag(text, tags, "火锅", "火锅", "涮锅", "羊蝎子", "海底捞");
        addTag(text, tags, "烤肉", "烤肉", "烤串");
        addTag(text, tags, "烧烤", "烧烤", "炭火");
        addTag(text, tags, "日料", "寿司", "日料", "居酒屋");
        addTag(text, tags, "粤菜", "茶餐厅", "港式");
        addTag(text, tags, "江浙菜", "新白鹿", "杭帮菜", "江浙");
        addTag(text, tags, "面食", "面", "粉", "饺子", "馄饨");
        addTag(text, tags, "咖啡甜品", "咖啡", "甜品", "面包", "茶饮");
        addTag(text, tags, "轻食", "轻食", "沙拉", "低卡", "素食");
        addTag(text, tags, "热食", "火锅", "锅", "汤", "面");
        addTag(text, tags, "香辣", "川", "辣", "烤", "火锅");
        addTag(text, tags, "清淡", "寿司", "轻食", "茶餐厅", "江浙");
        if (tags.isEmpty()) tags.add("校园美食");
        return tags;
    }

    private void addTag(String text, Set<String> tags, String tag, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword.toLowerCase(Locale.ROOT))) {
                tags.add(tag);
                return;
            }
        }
    }

    private boolean containsAvoided(Shop shop, List<String> avoided) {
        if (avoided == null || avoided.isEmpty()) return false;
        String text = (shop.getName() + " " + shop.getAddress()).toLowerCase(Locale.ROOT);
        for (String avoid : avoided) {
            if (avoid != null && text.contains(avoid.toLowerCase(Locale.ROOT))) return true;
        }
        return false;
    }

    private boolean containsIgnoreCase(Set<String> tags, String value) {
        if (value == null) return false;
        for (String tag : tags) {
            if (tag.contains(value) || value.contains(tag)) return true;
        }
        return false;
    }

    private boolean sceneMatches(String scene, Set<String> tags, String shopName) {
        if ("夜宵".equals(scene)) return containsAny(shopName, "火锅", "烧烤", "烤肉", "酒");
        if ("约会".equals(scene)) return containsAny(shopName, "咖啡", "西餐", "日料", "甜品");
        if ("聚餐".equals(scene)) return containsAny(shopName, "火锅", "烤肉", "餐厅");
        if ("一人食".equals(scene)) return containsAny(shopName, "面", "粉", "饭", "寿司");
        return tags.contains("热食") || tags.contains("校园美食");
    }

    private boolean containsAny(String text, String... keywords) {
        return text != null && Arrays.stream(keywords).anyMatch(text::contains);
    }

    private String buildReason(Shop shop, FoodPreference preference, List<String> matched, Double distance) {
        List<String> reasons = new ArrayList<>();
        if (!matched.isEmpty()) reasons.add("符合你的" + String.join("、", new LinkedHashSet<>(matched)) + "偏好");
        if (preference.getMaxPrice() != null && shop.getAvgPrice() != null && shop.getAvgPrice() <= preference.getMaxPrice()) {
            reasons.add("人均约" + shop.getAvgPrice() + "元，在预算内");
        } else if (shop.getAvgPrice() != null) {
            reasons.add("人均约" + shop.getAvgPrice() + "元");
        }
        if (distance != null) reasons.add("距离约" + Math.round(distance * 10.0) / 10.0 + "公里");
        if (shop.getScore() != null) reasons.add("评分" + shop.getScore() / 10.0 + "分");
        return reasons.isEmpty() ? "综合评分、销量和校园场景推荐" : String.join("，", reasons);
    }

    private Double distanceKm(Double lat1, Double lon1, Double lat2, Double lon2) {
        if (lat1 == null || lon1 == null || lat2 == null || lon2 == null) return null;
        double earthRadius = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return earthRadius * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private double value(Number number) {
        return number == null ? 0 : number.doubleValue();
    }
}
