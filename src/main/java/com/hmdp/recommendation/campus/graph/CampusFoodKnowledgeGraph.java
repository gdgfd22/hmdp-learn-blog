package com.hmdp.recommendation.campus.graph;

import cn.hutool.core.util.StrUtil;
import com.hmdp.recommendation.campus.dto.CampusDish;
import com.hmdp.recommendation.campus.dto.CampusGraphStats;
import com.hmdp.recommendation.campus.dto.CampusStall;
import com.hmdp.recommendation.dto.FoodPreference;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class CampusFoodKnowledgeGraph {

    private final Neo4jCampusGraphGateway neo4jGateway;

    public CampusFoodKnowledgeGraph(Neo4jCampusGraphGateway neo4jGateway) {
        this.neo4jGateway = neo4jGateway;
    }

    private static final Map<String, Set<String>> CONCEPT_EXPANSIONS = new LinkedHashMap<>();

    static {
        CONCEPT_EXPANSIONS.put("海鲜", set("海鲜", "虾", "虾仁", "鱿鱼", "蛤蜊", "甲壳类", "软体动物"));
        CONCEPT_EXPANSIONS.put("乳制品", set("乳制品", "牛奶", "酸奶", "奶油", "乳糖"));
        CONCEPT_EXPANSIONS.put("花生", set("花生", "花生酱"));
        CONCEPT_EXPANSIONS.put("辣椒", set("辣椒", "麻辣", "香辣", "辣味"));
        CONCEPT_EXPANSIONS.put("麸质", set("麸质", "小麦", "面条", "面粉", "面皮"));
    }

    public CampusGraphFilterResult filter(List<CampusStall> stalls, FoodPreference preference) {
        FoodPreference safePreference = preference == null ? new FoodPreference() : preference;
        List<CampusStall> eligibleStalls = new ArrayList<>();
        Map<Long, String> excludedReasons = new LinkedHashMap<>();
        int inputDishes = 0;
        int eligibleDishes = 0;
        CampusGraphStats stats = calculateStats(stalls);

        for (CampusStall stall : stalls) {
            List<CampusDish> retained = new ArrayList<>();
            for (CampusDish dish : stall.getDishes()) {
                inputDishes++;
                String reason = exclusionReason(dish, safePreference);
                if (reason == null) {
                    retained.add(dish);
                    eligibleDishes++;
                } else {
                    excludedReasons.put(dish.getId(), reason);
                }
            }
            if (!retained.isEmpty()) eligibleStalls.add(copyWithDishes(stall, retained));
        }

        String executionMode = "IN_MEMORY_GRAPH";
        if (neo4jGateway.isAvailable()) {
            try {
                neo4jGateway.synchronize(stalls);
                Set<Long> eligibleIds = neo4jGateway.findEligibleDishIds(
                        stalls.isEmpty() ? "" : stalls.get(0).getCampusName(),
                        safePreference.getMaxPrice(), safePreference.getAvoidIngredients());
                eligibleStalls = retainDishIds(stalls, eligibleIds);
                eligibleDishes = eligibleIds.size();
                stats = neo4jGateway.readStats();
                executionMode = "NEO4J_BOLT";
            } catch (RuntimeException exception) {
                executionMode = "IN_MEMORY_GRAPH_FALLBACK";
            }
        }

        return new CampusGraphFilterResult()
                .setEligibleStalls(eligibleStalls)
                .setInputDishCount(inputDishes)
                .setEligibleDishCount(eligibleDishes)
                .setExcludedDishReasons(excludedReasons)
                .setStats(stats)
                .setExecutionMode(executionMode);
    }

    private String exclusionReason(CampusDish dish, FoodPreference preference) {
        if (!dish.isAvailable()) return "当前不可供应";
        if (preference.getMaxPrice() != null && dish.getPrice() != null && dish.getPrice() > preference.getMaxPrice()) {
            return "价格超过" + preference.getMaxPrice() + "元预算";
        }
        String corpus = corpus(dish);
        if (preference.getAvoidIngredients() != null) {
            for (String avoided : preference.getAvoidIngredients()) {
                if (StrUtil.isBlank(avoided)) continue;
                for (String expanded : expandConcept(avoided)) {
                    if (corpus.contains(expanded.toLowerCase(Locale.ROOT))) {
                        return "命中忌口/过敏概念：" + avoided + " → " + expanded;
                    }
                }
            }
        }
        return null;
    }

    private Set<String> expandConcept(String concept) {
        Set<String> expanded = CONCEPT_EXPANSIONS.get(concept);
        return expanded == null ? set(concept) : expanded;
    }

    private String corpus(CampusDish dish) {
        return (dish.getName() + " " + String.join(" ", dish.getAliases()) + " "
                + String.join(" ", dish.getTags()) + " " + String.join(" ", dish.getIngredients()) + " "
                + String.join(" ", dish.getAllergens())).toLowerCase(Locale.ROOT);
    }

    private CampusGraphStats calculateStats(List<CampusStall> stalls) {
        Set<String> canteens = new HashSet<>();
        Set<String> ingredients = new HashSet<>();
        Set<String> allergens = new HashSet<>();
        Set<String> tags = new HashSet<>();
        int dishCount = 0;
        int relationCount = 0;
        for (CampusStall stall : stalls) {
            canteens.add(stall.getCanteenName());
            tags.addAll(stall.getTags());
            relationCount += 2;
            for (CampusDish dish : stall.getDishes()) {
                dishCount++;
                ingredients.addAll(dish.getIngredients());
                allergens.addAll(dish.getAllergens());
                tags.addAll(dish.getTags());
                relationCount += 1 + dish.getIngredients().size() + dish.getAllergens().size() + dish.getTags().size();
            }
        }
        int nodeCount = 1 + canteens.size() + stalls.size() + dishCount
                + ingredients.size() + allergens.size() + tags.size();
        return new CampusGraphStats()
                .setNodeCount(nodeCount)
                .setRelationCount(relationCount)
                .setStallCount(stalls.size())
                .setDishCount(dishCount)
                .setIngredientCount(ingredients.size())
                .setAllergenCount(allergens.size())
                .setTagCount(tags.size());
    }

    private CampusStall copyWithDishes(CampusStall source, List<CampusDish> dishes) {
        return new CampusStall()
                .setId(source.getId())
                .setCampusName(source.getCampusName())
                .setCanteenName(source.getCanteenName())
                .setFloor(source.getFloor())
                .setName(source.getName())
                .setBusinessHours(source.getBusinessHours())
                .setTags(new ArrayList<>(source.getTags()))
                .setDishes(new ArrayList<>(dishes))
                .setSourceType(source.getSourceType())
                .setSourceTitle(source.getSourceTitle())
                .setSourceUrl(source.getSourceUrl())
                .setConfidence(source.getConfidence())
                .setLastVerifiedAt(source.getLastVerifiedAt())
                .setSimulated(source.isSimulated());
    }

    private List<CampusStall> retainDishIds(List<CampusStall> stalls, Set<Long> eligibleIds) {
        List<CampusStall> result = new ArrayList<>();
        for (CampusStall stall : stalls) {
            List<CampusDish> dishes = new ArrayList<>();
            for (CampusDish dish : stall.getDishes()) {
                if (eligibleIds.contains(dish.getId())) dishes.add(dish);
            }
            if (!dishes.isEmpty()) result.add(copyWithDishes(stall, dishes));
        }
        return result;
    }

    private static Set<String> set(String... values) {
        return new LinkedHashSet<>(Arrays.asList(values));
    }
}
