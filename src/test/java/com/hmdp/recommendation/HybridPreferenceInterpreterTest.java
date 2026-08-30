package com.hmdp.recommendation;

import com.hmdp.recommendation.dto.FoodPreference;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HybridPreferenceInterpreterTest {

    @Test
    void shouldPreferDeepSeekWhenConfigured() {
        DeepSeekPreferenceInterpreter deepSeek = mock(DeepSeekPreferenceInterpreter.class);
        OpenAiPreferenceInterpreter openAi = mock(OpenAiPreferenceInterpreter.class);
        RuleBasedPreferenceInterpreter rules = new RuleBasedPreferenceInterpreter();
        PreferenceInterpretation expected = new PreferenceInterpretation(
                new FoodPreference().setScene("社团聚餐"), "DEEPSEEK_JSON_OUTPUT");
        when(deepSeek.isAvailable()).thenReturn(true);
        when(deepSeek.interpret("帮我找聚餐店")).thenReturn(expected);

        PreferenceInterpretation actual = new HybridPreferenceInterpreter(deepSeek, openAi, rules)
                .interpret("帮我找聚餐店");

        assertEquals("DEEPSEEK_JSON_OUTPUT+RULE_GUARDRAIL", actual.getSource());
        assertEquals("社团聚餐", actual.getPreference().getScene());
    }

    @Test
    void shouldFallBackToRulesWhenProvidersAreUnavailable() {
        DeepSeekPreferenceInterpreter deepSeek = mock(DeepSeekPreferenceInterpreter.class);
        OpenAiPreferenceInterpreter openAi = mock(OpenAiPreferenceInterpreter.class);
        when(deepSeek.isAvailable()).thenReturn(false);
        when(openAi.isAvailable()).thenReturn(false);

        PreferenceInterpretation actual = new HybridPreferenceInterpreter(
                deepSeek, openAi, new RuleBasedPreferenceInterpreter())
                .interpret("夜宵不吃辣，人均30元");

        assertEquals("RULE", actual.getSource());
        assertEquals(Long.valueOf(30), actual.getPreference().getMaxPrice());
        assertEquals("夜宵", actual.getPreference().getScene());
    }
}
