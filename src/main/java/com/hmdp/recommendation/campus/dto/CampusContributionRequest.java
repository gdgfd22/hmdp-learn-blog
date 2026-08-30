package com.hmdp.recommendation.campus.dto;

import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

@Data
public class CampusContributionRequest {
    @NotBlank(message = "学校名称不能为空")
    @Size(max = 100, message = "学校名称不能超过100字")
    private String campusName;

    @NotBlank(message = "食堂名称不能为空")
    @Size(max = 100, message = "食堂名称不能超过100字")
    private String canteenName;

    @Size(max = 40, message = "楼层不能超过40字")
    private String floor;

    @NotBlank(message = "窗口名称不能为空")
    @Size(max = 100, message = "窗口名称不能超过100字")
    private String stallName;

    @Size(max = 80, message = "营业时间不能超过80字")
    private String businessHours;

    @Valid
    @Size(min = 1, max = 30, message = "请提交1到30个菜品")
    private List<CampusDishContribution> dishes = new ArrayList<>();

    @Size(max = 500, message = "来源链接不能超过500字")
    private String sourceUrl;

    @Size(max = 500, message = "补充说明不能超过500字")
    private String note;
}
