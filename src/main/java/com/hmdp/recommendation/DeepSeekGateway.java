package com.hmdp.recommendation;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class DeepSeekGateway {

    private final RestTemplate restTemplate;

    @Value("${hmdp.ai.deepseek.api-key:}")
    private String apiKey;

    @Value("${hmdp.ai.deepseek.base-url:https://api.deepseek.com}")
    private String baseUrl;

    @Value("${hmdp.ai.deepseek.model:deepseek-v4-flash}")
    private String model;

    public DeepSeekGateway(
            @Value("${hmdp.ai.deepseek.connect-timeout-ms:3000}") int connectTimeoutMs,
            @Value("${hmdp.ai.deepseek.read-timeout-ms:15000}") int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);
        this.restTemplate = new RestTemplate(factory);
    }

    public boolean isAvailable() {
        return StrUtil.isNotBlank(apiKey);
    }

    public String getModel() {
        return model;
    }

    public JSONObject createChatCompletion(JSONObject request) {
        if (!isAvailable()) throw new IllegalStateException("DEEPSEEK_API_KEY is not configured");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);
        ResponseEntity<String> response = restTemplate.postForEntity(
                trimTrailingSlash(baseUrl) + "/chat/completions",
                new HttpEntity<>(request.toString(), headers), String.class);
        if (!response.getStatusCode().is2xxSuccessful() || StrUtil.isBlank(response.getBody())) {
            throw new IllegalStateException("DeepSeek Chat API returned " + response.getStatusCodeValue());
        }
        return JSONUtil.parseObj(response.getBody());
    }

    public String extractContent(JSONObject response) {
        if (response == null || response.getJSONArray("choices") == null
                || response.getJSONArray("choices").isEmpty()) return "";
        JSONObject choice = response.getJSONArray("choices").getJSONObject(0);
        JSONObject message = choice == null ? null : choice.getJSONObject("message");
        return message == null ? "" : message.getStr("content", "");
    }

    private String trimTrailingSlash(String value) {
        return value != null && value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
