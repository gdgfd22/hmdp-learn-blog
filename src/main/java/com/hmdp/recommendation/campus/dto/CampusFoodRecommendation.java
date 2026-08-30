package com.hmdp.recommendation.campus.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Data
@Accessors(chain = true)
public class CampusFoodRecommendation implements java.io.Serializable {
    private CampusStall stall;
    private List<CampusDish> recommendedDishes = new ArrayList<>();
    private Double matchScore;
    private List<String> matchedTags = new ArrayList<>();
    private String reason;
}
