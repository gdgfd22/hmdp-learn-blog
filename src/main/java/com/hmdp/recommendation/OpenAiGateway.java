package com.hmdp.recommendation;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.hmdp.recommendation.dto.WebSource;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Component
public class OpenAiGateway {

    private final RestTemplate restTemplate;

    @Value("${hmdp.ai.openai.api-key:}")
    private String apiKey;

    @Value("${hmdp.ai.openai.base-url:https://api.openai.com/v1}")
    private String baseUrl;

    @Value("${hmdp.ai.openai.model:gpt-5.6-luna}")
    private String model;

    public OpenAiGateway(
            @Value("${hmdp.ai.openai.connect-timeout-ms:3000}") int connectTimeoutMs,
            @Value("${hmdp.ai.openai.read-timeout-ms:15000}") int readTimeoutMs) {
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

    public JSONObject createResponse(JSONObject request) {
        if (!isAvailable()) throw new IllegalStateException("OPENAI_API_KEY is not configured");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);
        ResponseEntity<String> response = restTemplate.postForEntity(
                baseUrl + "/responses", new HttpEntity<>(request.toString(), headers), String.class);
        if (!response.getStatusCode().is2xxSuccessful() || StrUtil.isBlank(response.getBody())) {
            throw new IllegalStateException("OpenAI Responses API returned " + response.getStatusCodeValue());
        }
        return JSONUtil.parseObj(response.getBody());
    }

    public OpenAiTextResult extractTextResult(JSONObject response) {
        JSONArray output = response.getJSONArray("output");
        List<WebSource> sources = new ArrayList<>();
        Set<String> seenUrls = new HashSet<>();
        String text = "";
        if (output == null) return new OpenAiTextResult(text, sources);
        for (int i = 0; i < output.size(); i++) {
            JSONObject item = output.getJSONObject(i);
            if (!"message".equals(item.getStr("type"))) continue;
            JSONArray content = item.getJSONArray("content");
            if (content == null) continue;
            for (int j = 0; j < content.size(); j++) {
                JSONObject part = content.getJSONObject(j);
                if (!"output_text".equals(part.getStr("type"))) continue;
                text = part.getStr("text", "");
                JSONArray annotations = part.getJSONArray("annotations");
                if (annotations == null) continue;
                for (int k = 0; k < annotations.size(); k++) {
                    JSONObject annotation = annotations.getJSONObject(k);
                    String url = annotation.getStr("url");
                    if (StrUtil.isNotBlank(url) && seenUrls.add(url)) {
                        sources.add(new WebSource(annotation.getStr("title", "公开网页来源"), url));
                    }
                }
            }
        }
        return new OpenAiTextResult(text, sources);
    }

    @Data
    @AllArgsConstructor
    public static class OpenAiTextResult {
        private String text;
        private List<WebSource> sources;
    }
}
