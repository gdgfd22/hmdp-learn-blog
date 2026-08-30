package com.hmdp.recommendation.campus.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Data
@Accessors(chain = true)
public class CampusDish implements java.io.Serializable {
    private Long id;
    private String name;
    private List<String> aliases = new ArrayList<>();
    private Long price;
    private List<String> tags = new ArrayList<>();
    private List<String> ingredients = new ArrayList<>();
    private List<String> allergens = new ArrayList<>();
    private Integer caloriesKcal;
    private Double proteinGrams;
    private String updatedAt;
    private boolean available = true;
}
