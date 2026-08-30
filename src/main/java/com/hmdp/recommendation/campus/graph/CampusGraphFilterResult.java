package com.hmdp.recommendation.campus.graph;

import com.hmdp.recommendation.campus.dto.CampusGraphStats;
import com.hmdp.recommendation.campus.dto.CampusStall;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
@Accessors(chain = true)
public class CampusGraphFilterResult implements java.io.Serializable {
    private List<CampusStall> eligibleStalls = new ArrayList<>();
    private Integer inputDishCount;
    private Integer eligibleDishCount;
    private Map<Long, String> excludedDishReasons = new LinkedHashMap<>();
    private CampusGraphStats stats;
    private String executionMode;
}
