package com.hmdp.recommendation.campus;

import com.hmdp.recommendation.campus.dto.CampusContributionReceipt;
import com.hmdp.recommendation.campus.dto.CampusContributionRequest;
import com.hmdp.recommendation.campus.dto.CampusStall;

import java.util.List;

public interface CampusCatalogRepository {
    List<CampusStall> findStalls(String campusName);

    CampusContributionReceipt saveContribution(CampusContributionRequest request, String identity);
}
