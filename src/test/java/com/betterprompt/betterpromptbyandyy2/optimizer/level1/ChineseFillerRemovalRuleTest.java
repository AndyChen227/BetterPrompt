package com.betterprompt.betterpromptbyandyy2.optimizer.level1;

import com.betterprompt.betterpromptbyandyy2.model.RuleConfig;
import com.betterprompt.betterpromptbyandyy2.model.StepResult;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ChineseFillerRemovalRuleTest {

    private final ChineseFillerRemovalRule rule = new ChineseFillerRemovalRule();

    @Test
    void skipsEnglishOnlyInputEntirely() {
        String input = "Please explain recursion. Thanks!";

        StepResult step = rule.apply(input, lowAggressivenessConfig());

        assertThat(step.getOutputText()).isEqualTo(input);
        assertThat(step.getTokensSaved()).isZero();
        assertThat(step.getChanges()).containsExactly("未检测到中文,跳过");
    }

    @Test
    void removesStandaloneSelfDeprecationAtLowAggressiveness() {
        String input = "我是一个愚蠢的学生，这是为什么？";

        String output = rule.apply(input, lowAggressivenessConfig()).getOutputText();

        assertThat(output).isEqualTo("这是为什么？");
    }

    @Test
    void removesClosingThanksAtLowAggressiveness() {
        String input = "解释一下递归。谢谢!";

        String output = rule.apply(input, lowAggressivenessConfig()).getOutputText();

        assertThat(output).isEqualTo("解释一下递归。");
    }

    @Test
    void keepsSelfDeprecationLookalikeWithoutClosingBoundary() {
        String input = "我是一个愚蠢的学生的家长";

        StepResult step = rule.apply(input, lowAggressivenessConfig());

        assertThat(step.getOutputText()).isEqualTo(input);
        assertThat(step.getChanges()).anyMatch(change -> change.contains("未检测到可删除的中文客套"));
    }

    @Test
    void removesPolitePrefixAtMidAggressiveness() {
        String input = "请解释一下递归";

        String output = rule.apply(input, midAggressivenessConfig()).getOutputText();

        assertThat(output).isEqualTo("解释一下递归");
    }

    @Test
    void removesClosingPolitePhraseAsWholeInsteadOfSplittingPrefix() {
        String input = "解释一下递归，麻烦你了";

        StepResult step = rule.apply(input, midAggressivenessConfig());

        assertThat(step.getOutputText()).isEqualTo("解释一下递归");
        assertThat(step.getChanges()).anyMatch(change -> change.contains("删除结尾客套: '麻烦你了'"));
        assertThat(step.getChanges()).noneMatch(change -> change.contains("删除礼貌前缀"));
    }

    @Test
    void unwrapsPoliteShellKeepingInnerRequestAtHighAggressiveness() {
        String input = "你可以解释一下递归吗？";

        String output = rule.apply(input, highAggressivenessConfig()).getOutputText();

        assertThat(output).isEqualTo("解释一下递归");
    }

    @Test
    void neverRemovesProtectedInstructionPhrasesEvenAtHighAggressiveness() {
        String input = "我学的是java，请解释一下泛型，不要给我答案。";

        String output = rule.apply(input, highAggressivenessConfig()).getOutputText();

        assertThat(output).isEqualTo("我学的是java，解释一下泛型，不要给我答案。");
    }

    @Test
    void preservesQuotedFillerWhileRemovingClosingFiller() {
        String input = "解释一下 \"谢谢你\" 的语气，谢谢!";

        String output = rule.apply(input, lowAggressivenessConfig()).getOutputText();

        assertThat(output).isEqualTo("解释一下 \"谢谢你\" 的语气");
    }

    @Test
    void removesPolitePrefixWhenLineStartsWithFullWidthSpaceIndent() {
        String input = "　　请解释一下递归";

        StepResult step = rule.apply(input, midAggressivenessConfig());

        assertThat(step.getOutputText()).doesNotContain("请");
        assertThat(step.getOutputText()).contains("解释一下递归");
        assertThat(step.getChanges()).anyMatch(change -> change.contains("删除礼貌前缀: '请'"));
    }

    private RuleConfig lowAggressivenessConfig() {
        RuleConfig config = new RuleConfig();
        config.setEnabled(true);
        config.setParams(Map.of("aggressiveness", 20));
        return config;
    }

    private RuleConfig midAggressivenessConfig() {
        RuleConfig config = new RuleConfig();
        config.setEnabled(true);
        config.setParams(Map.of("aggressiveness", 50));
        return config;
    }

    private RuleConfig highAggressivenessConfig() {
        RuleConfig config = new RuleConfig();
        config.setEnabled(true);
        config.setParams(Map.of("aggressiveness", 85));
        return config;
    }
}
