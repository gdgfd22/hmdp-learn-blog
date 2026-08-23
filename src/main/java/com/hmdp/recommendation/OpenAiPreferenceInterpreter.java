package com.hmdp.recommendation;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.hmdp.recommendation.dto.FoodPreference;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Arrays;

@Slf4j
@Component
public class OpenAiPreferenceInterpreter implements PreferenceInterpreter {

    private final OpenAiGateway gateway;

    public OpenAiPreferenceInterpreter(OpenAiGateway gateway) {
        this.gateway = gateway;
    }

    public boolean isAvailable() {
        return gateway.isAvailable();
    }

    @Override
    public PreferenceInterpretation interpret(String query) {
        JSONObject request = new JSONObject()
                .set("model", gateway.getModel())
                .set("store", false)
                .set("reasoning", new JSONObject().set("effort", "low"))
                .set("input", new JSONArray()
                        .put(new JSONObject().set("role", "system").set("content",
                                "你是校园生活平台的需求解析器。只提取用户明确表达的餐饮偏好；未提及的数值使用0，字符串使用空字符串，数组使用空数组。"))
                        .put(new JSONObject().set("role", "user").set("content", query)))
                .set("text", new JSONObject().set("format", buildFormat()));
        JSONObject response = gateway.createResponse(request);
        String text = gateway.extractTextResult(response).getText();
        FoodPreference preference = JSONUtil.toBean(JSONUtil.parseObj(text), FoodPreference.class);
        normalizeZeroValues(preference);
        return new PreferenceInterpretation(preference, "OPENAI_STRUCTURED_OUTPUT");
    }

    private JSONObject buildFormat() {
        JSONObject properties = new JSONObject()
                .set("cuisines", stringArray())
                .set("tastes", stringArray())
                .set("avoidIngredients", stringArray())
                .set("maxPrice", new JSONObject().set("type", "integer").set("minimum", 0))
                .set("maxDistanceKm", new JSONObject().set("type", "number").set("minimum", 0))
                .set("scene", new JSONObject().set("type", "string"))
                .set("dietaryGoal", new JSONObject().set("type", "string"));
        JSONObject schema = new JSONObject()
                .set("type", "object")
                .set("properties", properties)
                .set("required", Arrays.asList("cuisines", "tastes", "avoidIngredients", "maxPrice", "maxDistanceKm", "scene", "dietaryGoal"))
                .set("additionalProperties", false);
        return new JSONObject()
                .set("type", "json_schema")
                .set("name", "campus_food_preference")
                .set("strict", true)
                .set("schema", schema);
    }

    private JSONObject stringArray() {
        return new JSONObject().set("type", "array").set("items", new JSONObject().set("type", "string"));
    }

    private void normalizeZeroValues(FoodPreference preference) {
        if (preference.getMaxPrice() != null && preference.getMaxPrice() <= 0) preference.setMaxPrice(null);
        if (preference.getMaxDistanceKm() != null && preference.getMaxDistanceKm() <= 0) preference.setMaxDistanceKm(null);
        if (preference.getScene() != null && preference.getScene().trim().isEmpty()) preference.setScene(null);
        if (preference.getDietaryGoal() != null && preference.getDietaryGoal().trim().isEmpty()) preference.setDietaryGoal(null);
    }
}
