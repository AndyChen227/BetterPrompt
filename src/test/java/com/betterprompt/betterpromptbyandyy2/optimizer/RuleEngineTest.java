package com.betterprompt.betterpromptbyandyy2.optimizer;

import com.betterprompt.betterpromptbyandyy2.model.OptimizationRequest;
import com.betterprompt.betterpromptbyandyy2.model.RuleConfig;
import com.betterprompt.betterpromptbyandyy2.model.StepResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RuleEngineTest {

    @Test
    void preservesRuleProvidedNonBlankStatus() {
        RuleEngine engine = new RuleEngine(List.of(new Rule() {
            @Override public String getRuleId() { return "customRule"; }
            @Override public String getRuleName() { return "Custom Rule"; }
            @Override public String getRuleLevel() { return "Level 1"; }
            @Override public String getDescription() { return "Test rule"; }

            @Override
            public StepResult apply(String inputText, RuleConfig config) {
                StepResult step = new StepResult();
                step.setRuleName(getRuleName());
                step.setRuleLevel(getRuleLevel());
                step.setInputText(inputText);
                step.setOutputText(inputText);
                step.setTokensBefore(TokenCounter.count(inputText));
                step.setTokensAfter(TokenCounter.count(inputText));
                step.setTokensSaved(0);
                step.setChanges(List.of("custom status"));
                step.setStatus("custom");
                return step;
            }
        }));

        RuleConfig config = new RuleConfig();
        config.setEnabled(true);

        OptimizationRequest request = new OptimizationRequest();
        request.setPrompt("Keep status");
        request.setRules(Map.of("customRule", config));

        assertThat(engine.optimize(request).getSteps().get(0).getStatus()).isEqualTo("custom");
    }
}
