package com.hmdp.recommendation.campus.dto;

import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

@Data
public class CampusDishContribution {
    @NotBlank(message = "菜品名称不能为空")
    @Size(max = 80, message = "菜品名称不能超过80字")
    private String name;

    @NotNull(message = "菜品价格不能为空")
    @Min(value = 0, message = "菜品价格不能小于0")
    private Long price;

    @Size(max = 10, message = "菜品标签不能超过10个")
    private List<String> tags = new ArrayList<>();
}
