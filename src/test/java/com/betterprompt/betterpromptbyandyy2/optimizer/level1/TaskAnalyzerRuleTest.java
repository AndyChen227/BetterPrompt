package com.betterprompt.betterpromptbyandyy2.optimizer.level1;

import com.betterprompt.betterpromptbyandyy2.model.RuleConfig;
import com.betterprompt.betterpromptbyandyy2.model.StepResult;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TaskAnalyzerRuleTest {

    private final TaskAnalyzerRule rule = new TaskAnalyzerRule();

    @Test
    void classifiesEmailWritingPromptAsWritingNotCoding() {
        StepResult result = rule.apply("Write an email to Rachel.", new RuleConfig());

        assertThat(result.getChanges()).anySatisfy(change -> {
            assertThat(change).contains("WRITING");
            assertThat(change).doesNotContain("CODING");
        });
    }
}
