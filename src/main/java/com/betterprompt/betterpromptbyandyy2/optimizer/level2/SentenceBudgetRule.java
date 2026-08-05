package com.betterprompt.betterpromptbyandyy2.optimizer.level2;

import com.betterprompt.betterpromptbyandyy2.model.RuleConfig;
import com.betterprompt.betterpromptbyandyy2.model.StepResult;
import com.betterprompt.betterpromptbyandyy2.optimizer.Rule;
import com.betterprompt.betterpromptbyandyy2.optimizer.TokenCounter;
import com.betterprompt.betterpromptbyandyy2.optimizer.util.SentenceSplitter;

import java.util.ArrayList;
import java.util.List;

/**
 * Limits prompt length by sentence count.
 *
 * Scope boundary:
 *   This rule keeps the first N complete sentences only.
 *   It does not limit word count; LengthControlRule is the final hard word-budget guard.
 *
 * 分句与"是否已收尾"两处判定都走 SentenceSplitter,不再各自手写终止符字面量
 * —— 本规则曾有两套 ASCII-only 判定(分句正则 + 省略号拼接的 endsWith),
 * 中文既数不出句子、截断后也拼不出与英文一致的形态。
 */
public class SentenceBudgetRule implements Rule {

    private static final int DEFAULT_MAX_SENTENCES = 3;

    @Override public String getRuleId()      { return "sentenceBudget"; }
    @Override public String getRuleName()    { return "Sentence Budget"; }
    @Override public String getRuleLevel()   { return "Level 2"; }
    @Override public String getDescription() { return "Limits prompt length by maximum sentence count"; }

    @Override
    public StepResult apply(String inputText, RuleConfig config) {
        if (inputText == null) inputText = "";
        int tokensBefore = TokenCounter.count(inputText);

        int maxSentences = config.getIntParam("maxSentences", DEFAULT_MAX_SENTENCES);
        if (maxSentences <= 0) maxSentences = DEFAULT_MAX_SENTENCES;

        String result = inputText;
        String changeMsg;

        if (inputText.trim().isEmpty()) {
            changeMsg = "[sentenceBudget] 输入为空，无需处理";
        } else {
            List<String> sentences = splitSentences(inputText);
            int sentenceCount = sentences.size();

            if (sentenceCount <= maxSentences) {
                changeMsg = "[sentenceBudget] 句子数 " + sentenceCount + " ≤ maxSentences " + maxSentences + "，无需截断";
            } else {
                result = String.join(" ", sentences.subList(0, maxSentences));
                result = result + (endsWithTerminator(result) ? " ..." : "...");
                changeMsg = "[sentenceBudget] 保留前 " + maxSentences + " 句 (原 " + sentenceCount + " 句)";
            }
        }

        int tokensAfter = TokenCounter.count(result);

        StepResult step = new StepResult();
        step.setRuleName(getRuleName());
        step.setRuleLevel(getRuleLevel());
        step.setInputText(inputText);
        step.setOutputText(result);
        step.setTokensBefore(tokensBefore);
        step.setTokensAfter(tokensAfter);
        step.setTokensSaved(tokensBefore - tokensAfter);
        step.setChanges(List.of(changeMsg));
        return step;
    }

    /**
     * 截断后是否已经收尾 —— 决定省略号拼成 "句。 ..." 还是 "半句..."。
     * 终止符集合与分句同源(SentenceSplitter.isTerminator),中英一致。
     */
    private boolean endsWithTerminator(String text) {
        return !text.isEmpty() && SentenceSplitter.isTerminator(text.charAt(text.length() - 1));
    }

    private List<String> splitSentences(String text) {
        String normalized = text.trim().replaceAll(SentenceSplitter.WHITESPACE + "+", " ");
        List<String> sentences = SentenceSplitter.splitTrimmed(normalized);
        // 整段都是终止符(如 "...")时 splitTrimmed 返回空,兜底为整体一句,
        // 与内联正则时代的行为保持一致。
        if (sentences.isEmpty() && !normalized.isEmpty()) {
            sentences = new ArrayList<>(List.of(normalized));
        }
        return sentences;
    }
}
