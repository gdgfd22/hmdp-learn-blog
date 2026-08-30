package com.hmdp.recommendation.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Data
@Accessors(chain = true)
public class FoodPreference implements java.io.Serializable {
    private List<String> cuisines = new ArrayList<>();
    private List<String> tastes = new ArrayList<>();
    private List<String> avoidIngredients = new ArrayList<>();
    private Long maxPrice;
    private Double maxDistanceKm;
    private String scene;
    private String dietaryGoal;
}
