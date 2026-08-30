package com.hmdp.recommendation.campus;

import com.hmdp.recommendation.campus.dto.CampusContributionReceipt;
import com.hmdp.recommendation.campus.dto.CampusContributionRequest;
import com.hmdp.recommendation.campus.dto.CampusFoodRecommendation;
import com.hmdp.recommendation.campus.dto.CampusStall;
import com.hmdp.recommendation.campus.dto.CampusWorkflowResult;
import com.hmdp.recommendation.campus.workflow.CampusRecommendationWorkflow;
import com.hmdp.recommendation.dto.FoodPreference;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CampusFoodService {

    private final CampusCatalogRepository repository;
    private final CampusRecommendationWorkflow workflow;

    public CampusFoodService(CampusCatalogRepository repository, CampusRecommendationWorkflow workflow) {
        this.repository = repository;
        this.workflow = workflow;
    }

    public List<CampusStall> listStalls(String campusName) {
        return repository.findStalls(campusName);
    }

    public List<CampusFoodRecommendation> recommend(String campusName, String query,
                                                     FoodPreference preference, int limit) {
        return recommendWithTrace(campusName, query, preference, limit).getRecommendations();
    }

    public CampusWorkflowResult recommendWithTrace(String campusName, String query,
                                                    FoodPreference preference, int limit) {
        return workflow.execute(campusName, query, preference, limit);
    }

    public CampusContributionReceipt contribute(CampusContributionRequest request, String identity) {
        return repository.saveContribution(request, identity);
    }
}
