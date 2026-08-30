package com.hmdp.recommendation.campus.dto;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class CampusGraphStats implements java.io.Serializable {
    private Integer nodeCount;
    private Integer relationCount;
    private Integer stallCount;
    private Integer dishCount;
    private Integer ingredientCount;
    private Integer allergenCount;
    private Integer tagCount;
}
