package com.hmdp.recommendation.campus.workflow;

import cn.hutool.core.util.StrUtil;
import com.hmdp.recommendation.campus.CampusCatalogRepository;
import com.hmdp.recommendation.campus.CampusFoodRecommendationEngine;
import com.hmdp.recommendation.campus.dto.CampusFoodRecommendation;
import com.hmdp.recommendation.campus.dto.CampusStall;
import com.hmdp.recommendation.campus.dto.CampusWorkflowResult;
import com.hmdp.recommendation.campus.dto.CampusWorkflowTraceStep;
import com.hmdp.recommendation.campus.graph.CampusFoodKnowledgeGraph;
import com.hmdp.recommendation.campus.graph.CampusGraphFilterResult;
import com.hmdp.recommendation.dto.FoodPreference;
import org.bsc.langgraph4j.CompiledGraph;
import org.bsc.langgraph4j.GraphStateException;
import org.bsc.langgraph4j.StateGraph;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.bsc.langgraph4j.StateGraph.END;
import static org.bsc.langgraph4j.StateGraph.START;
import static org.bsc.langgraph4j.action.AsyncNodeAction.node_async;

@Component
public class CampusRecommendationWorkflow {

    private final CampusCatalogRepository repository;
    private final CampusFoodKnowledgeGraph knowledgeGraph;
    private final CampusFoodRecommendationEngine engine = new CampusFoodRecommendationEngine();
    private final CompiledGraph<CampusRecommendationState> graph;

    public CampusRecommendationWorkflow(CampusCatalogRepository repository,
                                        CampusFoodKnowledgeGraph knowledgeGraph) {
        this.repository = repository;
        this.knowledgeGraph = knowledgeGraph;
        this.graph = compileGraph();
    }

    public CampusWorkflowResult execute(String campusName, String query, FoodPreference preference, int limit) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put(CampusRecommendationState.CAMPUS_NAME, campusName);
        input.put(CampusRecommendationState.QUERY, StrUtil.nullToEmpty(query));
        input.put(CampusRecommendationState.PREFERENCE, preference == null ? new FoodPreference() : preference);
        input.put(CampusRecommendationState.LIMIT, limit);
        Optional<CampusRecommendationState> finalState = graph.invoke(input);
        return finalState.orElseThrow(() -> new IllegalStateException("LangGraph4j 校园推荐工作流没有返回最终状态"))
                .result();
    }

    private CompiledGraph<CampusRecommendationState> compileGraph() {
        try {
            return new StateGraph<>(CampusRecommendationState.SCHEMA, CampusRecommendationState::new)
                    .addNode("load_catalog", node_async(this::loadCatalog))
                    .addNode("graph_safety_filter", node_async(this::filterByKnowledgeGraph))
                    .addNode("rank_candidates", node_async(this::rankCandidates))
                    .addNode("explain_results", node_async(this::explainResults))
                    .addEdge(START, "load_catalog")
                    .addEdge("load_catalog", "graph_safety_filter")
                    .addEdge("graph_safety_filter", "rank_candidates")
                    .addEdge("rank_candidates", "explain_results")
                    .addEdge("explain_results", END)
                    .compile();
        } catch (GraphStateException exception) {
            throw new IllegalStateException("无法编译 LangGraph4j 校园推荐工作流", exception);
        }
    }

    private Map<String, Object> loadCatalog(CampusRecommendationState state) {
        List<CampusStall> stalls = repository.findStalls(state.campusName());
        int dishCount = stalls.stream().mapToInt(stall -> stall.getDishes().size()).sum();
        return updates(CampusRecommendationState.STALLS, stalls, step("load_catalog", "加载校园菜单",
                "已载入 " + stalls.size() + " 个窗口、" + dishCount + " 道菜", stalls.size(), dishCount));
    }

    private Map<String, Object> filterByKnowledgeGraph(CampusRecommendationState state) {
        CampusGraphFilterResult filtered = knowledgeGraph.filter(state.stalls(), state.preference());
        int excluded = filtered.getInputDishCount() - filtered.getEligibleDishCount();
        return updates(CampusRecommendationState.FILTERED, filtered, step("graph_safety_filter", "知识图谱约束",
                "按预算、忌口和过敏关系排除 " + excluded + " 道菜",
                filtered.getInputDishCount(), filtered.getEligibleDishCount()));
    }

    private Map<String, Object> rankCandidates(CampusRecommendationState state) {
        CampusGraphFilterResult filtered = state.filtered();
        List<CampusFoodRecommendation> recommendations = engine.rank(
                filtered.getEligibleStalls(), state.query(), state.preference(), state.limit());
        return updates(CampusRecommendationState.RECOMMENDATIONS, recommendations,
                step("rank_candidates", "候选加权排序", "结合口味、场景、营养和数据可信度完成排序",
                        filtered.getEligibleStalls().size(), recommendations.size()));
    }

    private Map<String, Object> explainResults(CampusRecommendationState state) {
        List<CampusFoodRecommendation> recommendations = state.recommendations();
        boolean clarification = recommendations.isEmpty() || lacksPreference(state.query(), state.preference());
        CampusWorkflowTraceStep explainStep = step("explain_results", "生成可解释理由", clarification
                        ? "信息不足，生成追问以缩小推荐范围" : "已为每个候选生成命中偏好与价格说明",
                recommendations.size(), recommendations.size());
        List<CampusWorkflowTraceStep> completeTrace = new ArrayList<>(state.trace());
        completeTrace.add(explainStep);
        CampusWorkflowResult result = new CampusWorkflowResult()
                .setRecommendations(recommendations)
                .setTrace(completeTrace)
                .setGraphStats(state.filtered().getStats())
                .setClarificationRequired(clarification)
                .setClarificationQuestion(clarification ? "你更看重预算、口味、营养还是就餐距离？" : null)
                .setExecutionMode(state.filtered().getExecutionMode() + "+LANGGRAPH4J_1_8_20");
        Map<String, Object> updates = updates(CampusRecommendationState.RESULT, result, explainStep);
        return updates;
    }

    private Map<String, Object> updates(String key, Object value, CampusWorkflowTraceStep traceStep) {
        Map<String, Object> updates = new LinkedHashMap<>();
        updates.put(key, value);
        updates.put(CampusRecommendationState.TRACE, traceStep);
        return updates;
    }

    private boolean lacksPreference(String query, FoodPreference preference) {
        return StrUtil.isBlank(query)
                && preference.getMaxPrice() == null
                && empty(preference.getCuisines())
                && empty(preference.getTastes())
                && StrUtil.isBlank(preference.getScene())
                && StrUtil.isBlank(preference.getDietaryGoal());
    }

    private boolean empty(List<String> values) {
        return values == null || values.isEmpty();
    }

    private CampusWorkflowTraceStep step(String node, String label, String summary, int input, int output) {
        return new CampusWorkflowTraceStep().setNode(node).setLabel(label).setStatus("COMPLETED")
                .setSummary(summary).setInputCount(input).setOutputCount(output).setDeterministic(true);
    }
}
