package com.hmdp.recommendation.campus.workflow;

import com.hmdp.recommendation.campus.dto.CampusFoodRecommendation;
import com.hmdp.recommendation.campus.dto.CampusStall;
import com.hmdp.recommendation.campus.dto.CampusWorkflowResult;
import com.hmdp.recommendation.campus.dto.CampusWorkflowTraceStep;
import com.hmdp.recommendation.campus.graph.CampusGraphFilterResult;
import com.hmdp.recommendation.dto.FoodPreference;
import org.bsc.langgraph4j.state.AgentState;
import org.bsc.langgraph4j.state.Channel;
import org.bsc.langgraph4j.state.Channels;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CampusRecommendationState extends AgentState {

    public static final String CAMPUS_NAME = "campusName";
    public static final String QUERY = "query";
    public static final String PREFERENCE = "preference";
    public static final String LIMIT = "limit";
    public static final String STALLS = "stalls";
    public static final String FILTERED = "filtered";
    public static final String RECOMMENDATIONS = "recommendations";
    public static final String TRACE = "trace";
    public static final String RESULT = "result";

    public static final Map<String, Channel<?>> SCHEMA;

    static {
        Map<String, Channel<?>> schema = new LinkedHashMap<>();
        schema.put(CAMPUS_NAME, Channels.base(() -> ""));
        schema.put(QUERY, Channels.base(() -> ""));
        schema.put(PREFERENCE, Channels.base(FoodPreference::new));
        schema.put(LIMIT, Channels.base(() -> 6));
        schema.put(STALLS, Channels.base(ArrayList::new));
        schema.put(FILTERED, Channels.base(CampusGraphFilterResult::new));
        schema.put(RECOMMENDATIONS, Channels.base(ArrayList::new));
        schema.put(TRACE, Channels.appender(ArrayList::new));
        schema.put(RESULT, Channels.base(CampusWorkflowResult::new));
        SCHEMA = Collections.unmodifiableMap(schema);
    }

    public CampusRecommendationState(Map<String, Object> initData) {
        super(initData);
    }

    public String campusName() {
        return this.<String>value(CAMPUS_NAME).orElse("");
    }

    public String query() {
        return this.<String>value(QUERY).orElse("");
    }

    public FoodPreference preference() {
        return this.<FoodPreference>value(PREFERENCE).orElseGet(FoodPreference::new);
    }

    public Integer limit() {
        return this.<Integer>value(LIMIT).orElse(6);
    }

    @SuppressWarnings("unchecked")
    public List<CampusStall> stalls() {
        return this.<List<CampusStall>>value(STALLS).orElseGet(Collections::emptyList);
    }

    public CampusGraphFilterResult filtered() {
        return this.<CampusGraphFilterResult>value(FILTERED).orElseGet(CampusGraphFilterResult::new);
    }

    @SuppressWarnings("unchecked")
    public List<CampusFoodRecommendation> recommendations() {
        return this.<List<CampusFoodRecommendation>>value(RECOMMENDATIONS).orElseGet(Collections::emptyList);
    }

    @SuppressWarnings("unchecked")
    public List<CampusWorkflowTraceStep> trace() {
        return this.<List<CampusWorkflowTraceStep>>value(TRACE).orElseGet(Collections::emptyList);
    }

    public CampusWorkflowResult result() {
        return this.<CampusWorkflowResult>value(RESULT).orElseGet(CampusWorkflowResult::new);
    }
}
