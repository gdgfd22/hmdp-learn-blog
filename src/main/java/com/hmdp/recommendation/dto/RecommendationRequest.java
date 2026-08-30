package com.hmdp.recommendation.dto;

import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.Size;

@Data
public class RecommendationRequest {
    @Size(max = 300, message = "需求描述不能超过300字")
    private String query;
    private String campusName;
    private String city;
    private Double longitude;
    private Double latitude;
    private Integer limit = 6;
    private Boolean includeCampus = Boolean.TRUE;
    private Boolean includeWeb = Boolean.TRUE;
    @Valid
    private FoodPreference preference;
}
