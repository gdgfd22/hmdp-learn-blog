package com.hmdp.recommendation.dto;

import com.hmdp.recommendation.campus.dto.CampusFoodRecommendation;
import com.hmdp.recommendation.campus.dto.CampusGraphStats;
import com.hmdp.recommendation.campus.dto.CampusWorkflowTraceStep;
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
    private List<CampusFoodRecommendation> campusRecommendations = new ArrayList<>();
    private String campusDataMode;
    private String campusWorkflowMode;
    private CampusGraphStats campusGraphStats;
    private List<CampusWorkflowTraceStep> campusReasoningTrace = new ArrayList<>();
    private boolean campusClarificationRequired;
    private String campusClarificationQuestion;
    private WebDiscovery webDiscovery;
}
