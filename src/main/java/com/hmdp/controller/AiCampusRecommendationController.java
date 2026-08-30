package com.hmdp.controller;

import cn.hutool.core.util.StrUtil;
import com.hmdp.dto.Result;
import com.hmdp.dto.UserDTO;
import com.hmdp.recommendation.FoodRecommendationService;
import com.hmdp.recommendation.campus.CampusFoodService;
import com.hmdp.recommendation.campus.dto.CampusContributionRequest;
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
    private final CampusFoodService campusFoodService;

    public AiCampusRecommendationController(FoodRecommendationService recommendationService,
                                            CampusFoodService campusFoodService) {
        this.recommendationService = recommendationService;
        this.campusFoodService = campusFoodService;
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

    @GetMapping("/canteens")
    public Result canteens(@RequestParam(value = "campusName", required = false) String campusName) {
        return Result.ok(campusFoodService.listStalls(campusName));
    }

    @PostMapping("/contributions")
    public Result contribute(@Valid @RequestBody CampusContributionRequest request,
                             @RequestHeader(value = "X-Device-Id", required = false) String deviceId) {
        return Result.ok(campusFoodService.contribute(request, identity(deviceId)));
    }

    private String identity(String deviceId) {
        UserDTO user = UserHolder.getUser();
        if (user != null && user.getId() != null) return "user:" + user.getId();
        return "device:" + StrUtil.blankToDefault(deviceId, "campus-demo");
    }
}
