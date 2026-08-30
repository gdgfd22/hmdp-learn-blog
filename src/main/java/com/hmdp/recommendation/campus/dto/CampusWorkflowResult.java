package com.hmdp.recommendation.campus.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Data
@Accessors(chain = true)
public class CampusWorkflowResult implements java.io.Serializable {
    private List<CampusFoodRecommendation> recommendations = new ArrayList<>();
    private List<CampusWorkflowTraceStep> trace = new ArrayList<>();
    private CampusGraphStats graphStats;
    private boolean clarificationRequired;
    private String clarificationQuestion;
    private String executionMode;
}
