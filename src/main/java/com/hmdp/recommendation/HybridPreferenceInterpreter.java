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
        if (deepSeekInterpreter.isAvailable()) {
            try {
                return deepSeekInterpreter.interpret(query);
            } catch (Exception e) {
                log.warn("DeepSeek preference parsing failed, trying the next interpreter: {}", e.getMessage());
            }
        }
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
