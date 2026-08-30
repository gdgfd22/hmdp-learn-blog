package com.hmdp.recommendation;

import cn.hutool.core.util.StrUtil;
import com.hmdp.recommendation.dto.FoodPreference;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class RuleBasedPreferenceInterpreter implements PreferenceInterpreter {

    private static final Pattern PRICE_PATTERN = Pattern.compile(
            "(?:(?:人均|预算|不超过|最多|控制在)\\s*(\\d{2,4})\\s*(?:元|块|以内|左右)?|(\\d{2,4})\\s*(?:元|块)(?:以内|左右)?)");
    private static final Pattern DISTANCE_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(?:公里|km|KM)");
    private static final Map<String, String> CUISINE_KEYWORDS = new LinkedHashMap<>();
    private static final Map<String, String> TASTE_KEYWORDS = new LinkedHashMap<>();

    static {
        CUISINE_KEYWORDS.put("火锅", "火锅");
        CUISINE_KEYWORDS.put("烤肉", "烤肉");
        CUISINE_KEYWORDS.put("烧烤", "烧烤");
        CUISINE_KEYWORDS.put("日料", "日料");
        CUISINE_KEYWORDS.put("寿司", "日料");
        CUISINE_KEYWORDS.put("川菜", "川菜");
        CUISINE_KEYWORDS.put("江浙", "江浙菜");
        CUISINE_KEYWORDS.put("粤菜", "粤菜");
        CUISINE_KEYWORDS.put("茶餐厅", "粤菜");
        CUISINE_KEYWORDS.put("面", "面食");
        CUISINE_KEYWORDS.put("咖啡", "咖啡甜品");

        TASTE_KEYWORDS.put("清淡", "清淡");
        TASTE_KEYWORDS.put("不辣", "清淡");
        TASTE_KEYWORDS.put("微辣", "微辣");
        TASTE_KEYWORDS.put("辣", "香辣");
        TASTE_KEYWORDS.put("甜", "甜口");
        TASTE_KEYWORDS.put("热乎", "热食");
        TASTE_KEYWORDS.put("暖和", "热食");
    }

    @Override
    public PreferenceInterpretation interpret(String query) {
        FoodPreference preference = new FoodPreference();
        if (StrUtil.isBlank(query)) {
            return new PreferenceInterpretation(preference, "RULE");
        }
        for (Map.Entry<String, String> entry : CUISINE_KEYWORDS.entrySet()) {
            if (query.contains(entry.getKey())) addUnique(preference.getCuisines(), entry.getValue());
        }
        for (Map.Entry<String, String> entry : TASTE_KEYWORDS.entrySet()) {
            if (query.contains(entry.getKey())) addUnique(preference.getTastes(), entry.getValue());
        }
        if (query.contains("不要辣") || query.contains("不吃辣") || query.contains("忌辣")) {
            addUnique(preference.getAvoidIngredients(), "辣椒");
            preference.getTastes().remove("香辣");
            addUnique(preference.getTastes(), "清淡");
        }
        addAvoidIngredient(query, preference, "香菜");
        addAvoidIngredient(query, preference, "花生");
        addAvoidIngredient(query, preference, "海鲜");
        addAvoidIngredient(query, preference, "鸡蛋");
        addAvoidIngredient(query, preference, "大豆");
        addAvoidIngredient(query, preference, "麸质");
        if (containsAny(query, "乳糖不耐受", "牛奶过敏", "乳制品过敏", "不吃奶制品", "不要牛奶")) {
            addUnique(preference.getAvoidIngredients(), "乳制品");
        }

        Matcher priceMatcher = PRICE_PATTERN.matcher(query);
        if (priceMatcher.find()) {
            String price = priceMatcher.group(1) == null ? priceMatcher.group(2) : priceMatcher.group(1);
            preference.setMaxPrice(Long.valueOf(price));
        }
        Matcher distanceMatcher = DISTANCE_PATTERN.matcher(query);
        if (distanceMatcher.find()) preference.setMaxDistanceKm(Double.valueOf(distanceMatcher.group(1)));

        if (containsAny(query, "早餐", "早饭")) preference.setScene("早餐");
        else if (containsAny(query, "午餐", "午饭")) preference.setScene("午餐");
        else if (containsAny(query, "夜宵", "宵夜")) preference.setScene("夜宵");
        else if (containsAny(query, "聚餐", "团建")) preference.setScene("聚餐");
        else if (containsAny(query, "约会", "情侣")) preference.setScene("约会");
        else if (containsAny(query, "晚餐", "晚饭")) preference.setScene("晚餐");
        else if (containsAny(query, "一人食", "一个人")) preference.setScene("一人食");

        if (containsAny(query, "减脂", "低卡", "健身餐")) preference.setDietaryGoal("低卡减脂");
        return new PreferenceInterpretation(preference, "RULE");
    }

    private void addAvoidIngredient(String query, FoodPreference preference, String ingredient) {
        if (query.contains("不吃" + ingredient) || query.contains("不要" + ingredient) || query.contains(ingredient + "过敏")) {
            addUnique(preference.getAvoidIngredients(), ingredient);
        }
    }

    private boolean containsAny(String value, String... keywords) {
        for (String keyword : keywords) if (value.contains(keyword)) return true;
        return false;
    }

    private void addUnique(java.util.List<String> values, String value) {
        if (!values.contains(value)) values.add(value);
    }
}
