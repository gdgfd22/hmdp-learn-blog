package com.hmdp.controller;

import cn.hutool.core.util.StrUtil;
import com.hmdp.dto.Result;
import com.hmdp.dto.UserDTO;
import com.hmdp.recommendation.FoodRecommendationService;
import com.hmdp.recommendation.dto.FoodPreference;
import com.hmdp.recommendation.dto.RecommendationRequest;
import com.hmdp.utils.UserHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

@Validated
@RestController
@RequestMapping("/ai/campus")
public class AiCampusRecommendationController {

    private final FoodRecommendationService recommendationService;

    public AiCampusRecommendationController(FoodRecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @PostMapping("/recommendations")
    public Result recommend(@Valid @RequestBody RecommendationRequest request,
                            @RequestHeader(value = "X-Device-Id", required = false) String deviceId) {
        return Result.ok(recommendationService.recommend(request, identity(deviceId), deviceId));
    }

    @GetMapping("/preferences")
    public Result preference(@RequestHeader(value = "X-Device-Id", required = false) String deviceId) {
        return Result.ok(recommendationService.getPreference(identity(deviceId)));
    }

    @PutMapping("/preferences")
    public Result savePreference(@RequestBody FoodPreference preference,
                                 @RequestHeader(value = "X-Device-Id", required = false) String deviceId) {
        return Result.ok(recommendationService.savePreference(identity(deviceId), preference));
    }

    @PostMapping("/recommendations/{shopId}/click")
    public Result recordClick(@PathVariable Long shopId,
                              @RequestHeader(value = "X-Device-Id", required = false) String deviceId) {
        recommendationService.recordClick(shopId, deviceId);
        return Result.ok();
    }

    private String identity(String deviceId) {
        UserDTO user = UserHolder.getUser();
        if (user != null && user.getId() != null) return "user:" + user.getId();
        return "device:" + StrUtil.blankToDefault(deviceId, "campus-demo");
    }
}
