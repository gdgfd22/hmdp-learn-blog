package com.hmdp.recommendation.campus.dto;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class CampusWorkflowTraceStep implements java.io.Serializable {
    private String node;
    private String label;
    private String status;
    private String summary;
    private Integer inputCount;
    private Integer outputCount;
    private boolean deterministic;
}
