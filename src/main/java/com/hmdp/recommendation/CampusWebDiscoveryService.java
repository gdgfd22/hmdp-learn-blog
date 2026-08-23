package com.hmdp.recommendation;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import com.hmdp.recommendation.dto.FoodPreference;
import com.hmdp.recommendation.dto.WebDiscovery;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class CampusWebDiscoveryService {

    private final OpenAiGateway gateway;

    @Value("${hmdp.ai.campus.default-name:示例大学}")
    private String defaultCampusName;

    @Value("${hmdp.ai.campus.default-city:杭州}")
    private String defaultCity;

    public CampusWebDiscoveryService(OpenAiGateway gateway) {
        this.gateway = gateway;
    }

    public WebDiscovery discover(String campusName, String city, String query, FoodPreference preference) {
        if (!gateway.isAvailable()) {
            return new WebDiscovery().setAvailable(false)
                    .setSummary("配置 OPENAI_API_KEY 后，可搜索公开的小红书、点评及本地探店网页并展示可点击来源。");
        }
        String actualCampus = StrUtil.blankToDefault(campusName, defaultCampusName);
        String actualCity = StrUtil.blankToDefault(city, defaultCity);
        String prompt = "请搜索" + actualCity + actualCampus + "校内和校门周边的公开探店内容，优先查找可公开访问的小红书、点评、公众号和本地生活网页。"
                + "用户需求：" + StrUtil.blankToDefault(query, "适合学生、性价比高的校园周边美食") + "。"
                + "系统已提取的偏好：" + JSONUtil.toJsonStr(preference == null ? new FoodPreference() : preference) + "。"
                + "请给出3到5个值得进一步核实的地点或店铺，说明推荐依据、适合场景和大致消费水平。"
                + "不要声称无法从来源确认的信息；提醒用户营业时间和价格需要以商家最新信息为准。";

        JSONObject webSearch = new JSONObject()
                .set("type", "web_search")
                .set("search_context_size", "low")
                .set("user_location", new JSONObject()
                        .set("type", "approximate")
                        .set("country", "CN")
                        .set("city", actualCity)
                        .set("region", actualCity));
        JSONObject request = new JSONObject()
                .set("model", gateway.getModel())
                .set("store", false)
                .set("reasoning", new JSONObject().set("effort", "low"))
                .set("tools", new JSONArray().put(webSearch))
                .set("tool_choice", "auto")
                .set("input", prompt);
        try {
            OpenAiGateway.OpenAiTextResult result = gateway.extractTextResult(gateway.createResponse(request));
            return new WebDiscovery()
                    .setAvailable(true)
                    .setSummary(result.getText())
                    .setSources(result.getSources());
        } catch (Exception e) {
            log.warn("Campus web discovery failed: {}", e.getMessage());
            return new WebDiscovery().setAvailable(false)
                    .setSummary("网络探店搜索暂时不可用，本次先返回校内商户库推荐。");
        }
    }
}
