package com.hmdp.recommendation;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.hmdp.analytics.BehaviorEvent;
import com.hmdp.analytics.BehaviorEventPublisher;
import com.hmdp.analytics.BehaviorEventType;
import com.hmdp.entity.Shop;
import com.hmdp.mapper.ShopMapper;
import com.hmdp.recommendation.dto.FoodPreference;
import com.hmdp.recommendation.dto.RecommendationRequest;
import com.hmdp.recommendation.dto.RecommendationResponse;
import com.hmdp.recommendation.dto.ShopRecommendation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FoodRecommendationService {

    private final ShopMapper shopMapper;
    private final HybridPreferenceInterpreter preferenceInterpreter;
    private final UserPreferenceRepository preferenceRepository;
    private final CampusWebDiscoveryService webDiscoveryService;
    private final BehaviorEventPublisher eventPublisher;
    private final RecommendationEngine engine = new RecommendationEngine();

    @Value("${hmdp.ai.campus.default-name:示例大学}")
    private String defaultCampusName;

    public FoodRecommendationService(ShopMapper shopMapper,
                                     HybridPreferenceInterpreter preferenceInterpreter,
                                     UserPreferenceRepository preferenceRepository,
                                     CampusWebDiscoveryService webDiscoveryService,
                                     BehaviorEventPublisher eventPublisher) {
        this.shopMapper = shopMapper;
        this.preferenceInterpreter = preferenceInterpreter;
        this.preferenceRepository = preferenceRepository;
        this.webDiscoveryService = webDiscoveryService;
        this.eventPublisher = eventPublisher;
    }

    public RecommendationResponse recommend(RecommendationRequest request, String identity, String deviceId) {
        PreferenceInterpretation interpretation = preferenceInterpreter.interpret(request.getQuery());
        FoodPreference stored = preferenceRepository.find(identity);
        FoodPreference preference = FoodPreferenceMerger.merge(stored, request.getPreference(), interpretation.getPreference());
        int limit = request.getLimit() == null ? 6 : Math.min(Math.max(request.getLimit(), 1), 12);
        List<Shop> candidates = shopMapper.selectList(new QueryWrapper<Shop>()
                .eq("type_id", 1)
                .orderByDesc("score", "sold")
                .last("LIMIT 100"));
        List<ShopRecommendation> recommendations = engine.rank(candidates, preference,
                request.getLongitude(), request.getLatitude(), limit);

        for (ShopRecommendation recommendation : recommendations) {
            eventPublisher.publish(BehaviorEvent.of(BehaviorEventType.RECOMMENDATION_EXPOSURE)
                    .setShopId(recommendation.getShop().getId())
                    .setDeviceId(deviceId)
                    .addProperty("match_score", recommendation.getMatchScore())
                    .addProperty("preference_source", interpretation.getSource()));
        }

        String campusName = StrUtil.blankToDefault(request.getCampusName(), defaultCampusName);
        RecommendationResponse response = new RecommendationResponse()
                .setCampusName(campusName)
                .setPreferenceSource(interpretation.getSource())
                .setProfileApplied(stored != null)
                .setStrategy("校内商户硬条件过滤 → 画像与场景加权排序 → AI意图解析与公开网页探店补充")
                .setInterpretedPreference(preference)
                .setRecommendations(recommendations);
        if (!Boolean.FALSE.equals(request.getIncludeWeb())) {
            response.setWebDiscovery(webDiscoveryService.discover(campusName, request.getCity(), request.getQuery(), preference));
        }
        return response;
    }

    public FoodPreference getPreference(String identity) {
        FoodPreference preference = preferenceRepository.find(identity);
        return preference == null ? new FoodPreference() : preference;
    }

    public FoodPreference savePreference(String identity, FoodPreference preference) {
        preferenceRepository.save(identity, preference);
        return preference;
    }

    public void recordClick(Long shopId, String deviceId) {
        eventPublisher.publish(BehaviorEvent.of(BehaviorEventType.RECOMMENDATION_CLICK)
                .setShopId(shopId)
                .setDeviceId(deviceId));
    }
}
