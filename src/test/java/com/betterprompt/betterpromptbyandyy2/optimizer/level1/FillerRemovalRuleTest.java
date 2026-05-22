package com.betterprompt.betterpromptbyandyy2.optimizer.level1;

import com.betterprompt.betterpromptbyandyy2.model.RuleConfig;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FillerRemovalRuleTest {

    private final FillerRemovalRule rule = new FillerRemovalRule();

    @Test
    void preservesQuotedTextWhileRemovingClosingFiller() {
        String input = "Please explain why \"thanks in advance\" sounds polite. Thanks in advance.";

        String output = rule.apply(input, lowAggressivenessConfig()).getOutputText();

        assertThat(output).isEqualTo("Please explain why \"thanks in advance\" sounds polite.");
    }

    @Test
    void preservesInlineCodeWhileRemovingClosingFiller() {
        String input = "Explain `thanks in advance`. Thanks in advance.";

        String output = rule.apply(input, lowAggressivenessConfig()).getOutputText();

        assertThat(output).isEqualTo("Explain `thanks in advance`.");
    }

    private RuleConfig lowAggressivenessConfig() {
        RuleConfig config = new RuleConfig();
        config.setEnabled(true);
        config.setParams(Map.of("aggressiveness", 20));
        return config;
    }
}
