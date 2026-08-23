package com.hmdp.recommendation.dto;

import com.hmdp.entity.Shop;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Data
@Accessors(chain = true)
public class ShopRecommendation {
    private Shop shop;
    private Double matchScore;
    private Double distanceKm;
    private String reason;
    private List<String> matchedTags = new ArrayList<>();
}
