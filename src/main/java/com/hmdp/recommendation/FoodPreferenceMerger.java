package com.hmdp.recommendation;

import com.hmdp.recommendation.dto.FoodPreference;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public final class FoodPreferenceMerger {

    private FoodPreferenceMerger() {
    }

    public static FoodPreference merge(FoodPreference... preferences) {
        FoodPreference result = new FoodPreference();
        if (preferences == null) return result;
        for (FoodPreference preference : preferences) {
            if (preference == null) continue;
            result.setCuisines(mergeList(result.getCuisines(), preference.getCuisines()));
            result.setTastes(mergeList(result.getTastes(), preference.getTastes()));
            result.setAvoidIngredients(mergeList(result.getAvoidIngredients(), preference.getAvoidIngredients()));
            if (preference.getMaxPrice() != null) result.setMaxPrice(preference.getMaxPrice());
            if (preference.getMaxDistanceKm() != null) result.setMaxDistanceKm(preference.getMaxDistanceKm());
            if (notBlank(preference.getScene())) result.setScene(preference.getScene());
            if (notBlank(preference.getDietaryGoal())) result.setDietaryGoal(preference.getDietaryGoal());
        }
        return result;
    }

    private static List<String> mergeList(List<String> current, List<String> added) {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        if (current != null) values.addAll(current);
        if (added != null) values.addAll(added);
        return new ArrayList<>(values);
    }

    private static boolean notBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
