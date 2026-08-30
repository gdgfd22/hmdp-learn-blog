package com.hmdp.recommendation.campus.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Data
@Accessors(chain = true)
public class CampusStall implements java.io.Serializable {
    private Long id;
    private String campusName;
    private String canteenName;
    private String floor;
    private String name;
    private String businessHours;
    private List<String> tags = new ArrayList<>();
    private List<CampusDish> dishes = new ArrayList<>();
    private String sourceType;
    private String sourceTitle;
    private String sourceUrl;
    private Double confidence;
    private String lastVerifiedAt;
    private boolean simulated;
}
