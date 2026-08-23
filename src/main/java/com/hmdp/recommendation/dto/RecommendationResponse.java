package com.hmdp.recommendation.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Data
@Accessors(chain = true)
public class RecommendationResponse {
    private String campusName;
    private String preferenceSource;
    private String strategy;
    private boolean profileApplied;
    private FoodPreference interpretedPreference;
    private List<ShopRecommendation> recommendations = new ArrayList<>();
    private WebDiscovery webDiscovery;
}
