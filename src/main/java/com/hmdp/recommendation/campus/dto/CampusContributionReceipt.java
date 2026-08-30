package com.hmdp.recommendation.campus.dto;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class CampusContributionReceipt {
    private Long id;
    private String status;
    private String submittedAt;
    private String message;
}
