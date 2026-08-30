package com.hmdp.recommendation.campus.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class CampusDemoDataset {
    private String datasetVersion;
    private String generatedAt;
    private String description;
    private List<CampusStall> stalls = new ArrayList<>();
}
