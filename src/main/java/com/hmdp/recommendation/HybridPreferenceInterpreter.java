package com.hmdp.recommendation;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class HybridPreferenceInterpreter implements PreferenceInterpreter {

    private final OpenAiPreferenceInterpreter openAiInterpreter;
    private final RuleBasedPreferenceInterpreter ruleInterpreter;

    public HybridPreferenceInterpreter(OpenAiPreferenceInterpreter openAiInterpreter,
                                       RuleBasedPreferenceInterpreter ruleInterpreter) {
        this.openAiInterpreter = openAiInterpreter;
        this.ruleInterpreter = ruleInterpreter;
    }

    @Override
    public PreferenceInterpretation interpret(String query) {
        if (StrUtil.isBlank(query)) return ruleInterpreter.interpret(query);
        if (openAiInterpreter.isAvailable()) {
            try {
                return openAiInterpreter.interpret(query);
            } catch (Exception e) {
                log.warn("OpenAI preference parsing failed, falling back to rules: {}", e.getMessage());
            }
        }
        return ruleInterpreter.interpret(query);
    }
}
