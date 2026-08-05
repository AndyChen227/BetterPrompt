package com.betterprompt.betterpromptbyandyy2.optimizer.level1;

import com.betterprompt.betterpromptbyandyy2.model.RuleConfig;
import com.betterprompt.betterpromptbyandyy2.model.StepResult;
import com.betterprompt.betterpromptbyandyy2.optimizer.Rule;
import com.betterprompt.betterpromptbyandyy2.optimizer.TokenCounter;
import com.betterprompt.betterpromptbyandyy2.optimizer.util.ProtectedTextProcessor;
import com.betterprompt.betterpromptbyandyy2.optimizer.util.SentenceSplitter;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class DuplicateSentenceRemoverRule implements Rule {

    @Override public String getRuleId()      { return "duplicateSentenceRemover"; }
    @Override public String getRuleName()    { return "Duplicate Sentence Remover"; }
    @Override public String getRuleLevel()   { return "Level 1"; }
    @Override public String getDescription() { return "Removes fully duplicated sentences from the prompt"; }

    @Override
    public StepResult apply(String inputText, RuleConfig config) {
        if (inputText == null) inputText = "";
        int tokensBefore = TokenCounter.count(inputText);
        List<String> changes = new ArrayList<>();

        if (inputText.isEmpty()) {
            changes.add("[duplicateSentenceRemover] input is empty, no processing needed");
            return buildStep(inputText, inputText, tokensBefore, changes);
        }

        final boolean caseInsensitive = config == null ? true : config.getBooleanParam("caseInsensitive", true);
        final boolean keepFirst = config == null ? true : config.getBooleanParam("keepFirst", true);
        final int[] removedCount = {0};

        String result = ProtectedTextProcessor.transformOutsideProtectedText(
                inputText,
                normalText -> {
                    ReductionResult reduction = reduceNormalText(normalText, caseInsensitive, keepFirst, changes);
                    removedCount[0] += reduction.removedCount;
                    return reduction.changed ? preserveBoundaryWhitespace(normalText, reduction.text) : normalText;
                }
        );

        if (removedCount[0] > 0) {
            changes.add("[duplicateSentenceRemover] removed " + removedCount[0] + " duplicate sentence(s)");
        } else {
            changes.add("[duplicateSentenceRemover] no duplicate sentences detected");
        }

        return buildStep(inputText, result, tokensBefore, changes);
    }

    private ReductionResult reduceNormalText(
            String text,
            boolean caseInsensitive,
            boolean keepFirst,
            List<String> changes
    ) {
        List<String> sentences = SentenceSplitter.splitTrimmed(text);

        if (sentences.size() <= 1) {
            return new ReductionResult(text, false, 0);
        }

        List<String> keptSentences = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        int removedCount = 0;

        if (keepFirst) {
            for (String sentence : sentences) {
                String normalized = normalizeSentence(sentence, caseInsensitive);
                if (!seen.contains(normalized)) {
                    seen.add(normalized);
                    keptSentences.add(sentence);
                    continue;
                }

                removedCount++;
                changes.add("[duplicateSentenceRemover] removed duplicate sentence: \"" + sentence + "\"");
            }
        } else {
            for (int i = sentences.size() - 1; i >= 0; i--) {
                String sentence = sentences.get(i);
                String normalized = normalizeSentence(sentence, caseInsensitive);
                if (!seen.contains(normalized)) {
                    seen.add(normalized);
                    keptSentences.add(0, sentence);
                    continue;
                }

                removedCount++;
                changes.add("[duplicateSentenceRemover] removed duplicate sentence: \"" + sentence + "\"");
            }
        }

        return removedCount > 0
                ? new ReductionResult(String.join(" ", keptSentences), true, removedCount)
                : new ReductionResult(text, false, 0);
    }

    private StepResult buildStep(String inputText, String result, int tokensBefore, List<String> changes) {
        int tokensAfter = TokenCounter.count(result);

        StepResult step = new StepResult();
        step.setRuleName(getRuleName());
        step.setRuleLevel(getRuleLevel());
        step.setInputText(inputText);
        step.setOutputText(result);
        step.setTokensBefore(tokensBefore);
        step.setTokensAfter(tokensAfter);
        step.setTokensSaved(tokensBefore - tokensAfter);
        step.setChanges(changes);
        return step;
    }

    private String normalizeSentence(String sentence, boolean caseInsensitive) {
        // 空白与终止符两处定义都走 SentenceSplitter，与分句同源：
        // 旧实现的 \s+ 不认全角空格、[.!?]+$ 不认中文终止符，
        // 导致「递归是什么？」与「递归是什么」洗成两个不同的键，中文重复句去重失效。
        String normalized = sentence.trim()
                .replaceAll(SentenceSplitter.WHITESPACE + "+", " ")
                .replaceAll(SentenceSplitter.TERMINATOR_CLASS + "+$", "")
                .trim();

        if (caseInsensitive) {
            normalized = normalized.toLowerCase();
        }

        return normalized;
    }

    private String preserveBoundaryWhitespace(String originalText, String reducedText) {
        int leadingEnd = 0;
        while (leadingEnd < originalText.length() && Character.isWhitespace(originalText.charAt(leadingEnd))) {
            leadingEnd++;
        }

        int trailingStart = originalText.length();
        while (trailingStart > leadingEnd && Character.isWhitespace(originalText.charAt(trailingStart - 1))) {
            trailingStart--;
        }

        return originalText.substring(0, leadingEnd) + reducedText + originalText.substring(trailingStart);
    }

    private static class ReductionResult {
        private final String text;
        private final boolean changed;
        private final int removedCount;

        private ReductionResult(String text, boolean changed, int removedCount) {
            this.text = text;
            this.changed = changed;
            this.removedCount = removedCount;
        }
    }
}
