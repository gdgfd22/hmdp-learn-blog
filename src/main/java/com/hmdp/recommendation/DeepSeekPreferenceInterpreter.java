package com.hmdp.recommendation;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.hmdp.recommendation.dto.FoodPreference;
import org.springframework.stereotype.Component;

@Component
public class DeepSeekPreferenceInterpreter implements PreferenceInterpreter {

    private static final String OUTPUT_EXAMPLE = "{\"cuisines\":[],\"tastes\":[],\"avoidIngredients\":[],"
            + "\"maxPrice\":0,\"maxDistanceKm\":0,\"scene\":\"\",\"dietaryGoal\":\"\"}";

    private final DeepSeekGateway gateway;

    public DeepSeekPreferenceInterpreter(DeepSeekGateway gateway) {
        this.gateway = gateway;
    }

    public boolean isAvailable() {
        return gateway.isAvailable();
    }

    @Override
    public PreferenceInterpretation interpret(String query) {
        JSONObject request = new JSONObject()
                .set("model", gateway.getModel())
                .set("stream", false)
                .set("max_tokens", 800)
                .set("thinking", new JSONObject().set("type", "disabled"))
                .set("response_format", new JSONObject().set("type", "json_object"))
                .set("messages", new JSONArray()
                        .put(new JSONObject().set("role", "system").set("content",
                                "你是校园生活平台的餐饮需求解析器。只提取用户明确表达的信息，并输出一个 JSON 对象。"
                                        + "不得推荐店铺，不得增加用户没有表达的偏好。未提及的数值使用0，字符串使用空字符串，数组使用空数组。"
                                        + "JSON 格式示例：" + OUTPUT_EXAMPLE))
                        .put(new JSONObject().set("role", "user").set("content", query)));
        String content = gateway.extractContent(gateway.createChatCompletion(request));
        if (StrUtil.isBlank(content)) throw new IllegalStateException("DeepSeek returned empty JSON content");
        FoodPreference preference = JSONUtil.toBean(JSONUtil.parseObj(content), FoodPreference.class);
        normalize(preference);
        return new PreferenceInterpretation(preference, "DEEPSEEK_JSON_OUTPUT");
    }

    private void normalize(FoodPreference preference) {
        if (preference.getMaxPrice() != null && preference.getMaxPrice() <= 0) preference.setMaxPrice(null);
        if (preference.getMaxDistanceKm() != null && preference.getMaxDistanceKm() <= 0) preference.setMaxDistanceKm(null);
        if (StrUtil.isBlank(preference.getScene())) preference.setScene(null);
        if (StrUtil.isBlank(preference.getDietaryGoal())) preference.setDietaryGoal(null);
    }
}
