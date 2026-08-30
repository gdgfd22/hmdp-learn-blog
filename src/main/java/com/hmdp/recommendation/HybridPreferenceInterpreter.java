package com.hmdp.recommendation;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class HybridPreferenceInterpreter implements PreferenceInterpreter {

    private final DeepSeekPreferenceInterpreter deepSeekInterpreter;
    private final OpenAiPreferenceInterpreter openAiInterpreter;
    private final RuleBasedPreferenceInterpreter ruleInterpreter;

    public HybridPreferenceInterpreter(DeepSeekPreferenceInterpreter deepSeekInterpreter,
                                       OpenAiPreferenceInterpreter openAiInterpreter,
                                       RuleBasedPreferenceInterpreter ruleInterpreter) {
        this.deepSeekInterpreter = deepSeekInterpreter;
        this.openAiInterpreter = openAiInterpreter;
        this.ruleInterpreter = ruleInterpreter;
    }

    @Override
    public PreferenceInterpretation interpret(String query) {
        if (StrUtil.isBlank(query)) return ruleInterpreter.interpret(query);
        PreferenceInterpretation ruleResult = ruleInterpreter.interpret(query);
        if (deepSeekInterpreter.isAvailable()) {
            try {
                PreferenceInterpretation aiResult = deepSeekInterpreter.interpret(query);
                return new PreferenceInterpretation(
                        FoodPreferenceMerger.merge(ruleResult.getPreference(), aiResult.getPreference()),
                        aiResult.getSource() + "+RULE_GUARDRAIL");
            } catch (Exception e) {
                log.warn("DeepSeek preference parsing failed, trying the next interpreter: {}", e.getMessage());
            }
        }
        if (openAiInterpreter.isAvailable()) {
            try {
                PreferenceInterpretation aiResult = openAiInterpreter.interpret(query);
                return new PreferenceInterpretation(
                        FoodPreferenceMerger.merge(ruleResult.getPreference(), aiResult.getPreference()),
                        aiResult.getSource() + "+RULE_GUARDRAIL");
            } catch (Exception e) {
                log.warn("OpenAI preference parsing failed, falling back to rules: {}", e.getMessage());
            }
        }
        return ruleResult;
    }
}
