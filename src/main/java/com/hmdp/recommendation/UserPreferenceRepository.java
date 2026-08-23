package com.hmdp.recommendation;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.hmdp.recommendation.dto.FoodPreference;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.util.concurrent.TimeUnit;

@Slf4j
@Repository
public class UserPreferenceRepository {

    private static final String KEY_PREFIX = "ai:campus:preference:";
    private final StringRedisTemplate redisTemplate;

    public UserPreferenceRepository(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public FoodPreference find(String identity) {
        if (StrUtil.isBlank(identity)) return null;
        try {
            String json = redisTemplate.opsForValue().get(KEY_PREFIX + identity);
            return StrUtil.isBlank(json) ? null : JSONUtil.toBean(json, FoodPreference.class);
        } catch (Exception e) {
            log.debug("Preference cache unavailable: {}", e.getMessage());
            return null;
        }
    }

    public void save(String identity, FoodPreference preference) {
        if (StrUtil.isBlank(identity) || preference == null) return;
        try {
            redisTemplate.opsForValue().set(KEY_PREFIX + identity, JSONUtil.toJsonStr(preference), 30, TimeUnit.DAYS);
        } catch (Exception e) {
            log.warn("Failed to save preference profile: {}", e.getMessage());
        }
    }
}
