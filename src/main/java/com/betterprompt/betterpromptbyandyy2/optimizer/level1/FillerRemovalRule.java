package com.betterprompt.betterpromptbyandyy2.optimizer.level1;

import com.betterprompt.betterpromptbyandyy2.model.RuleConfig;
import com.betterprompt.betterpromptbyandyy2.model.StepResult;
import com.betterprompt.betterpromptbyandyy2.optimizer.Rule;
import com.betterprompt.betterpromptbyandyy2.optimizer.TokenCounter;
import com.betterprompt.betterpromptbyandyy2.optimizer.util.ProtectedTextProcessor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Filler Removal Rule - unified social-filler cleaner.
 *
 * Removes greetings, polite openers, mid-text filler words, and closing
 * remarks using the existing LOW/MEDIUM/HIGH tier patterns. Markdown fenced
 * code blocks, inline code, and quoted text are protected through
 * ProtectedTextProcessor and are not changed by filler removal.
 */
public class FillerRemovalRule implements Rule {

    private static final String[] PATTERNS_LOW = {
        "^\\s*good\\s+(morning|afternoon|evening)[,!.\\s]+",
        "^\\s*hello[,!.\\s]+",
        "^\\s*hi[,!.\\s]+",
        "^\\s*hey[,!.\\s]+"
    };

    private static final String[] PATTERNS_MEDIUM = {
        "^\\s*i was hoping you could\\s+",
        "^\\s*i need you to\\s+",
        "^\\s*would you please\\s+",
        "^\\s*could you please\\s+",
        "^\\s*can you please\\s+",
        "^\\s*could you\\s+",
        "^\\s*can you\\s+",
        "^\\s*would you\\s+",
        "^\\s*please\\s+"
    };

    private static final String[] PATTERNS_HIGH_OPENERS = {
        "^\\s*i am reaching out because\\s+",
        "^\\s*i hope you don'?t mind\\s+",
        "^\\s*i'?d like to ask\\s+",
        "^\\s*i would like to ask\\s+",
        "^\\s*i'?d like you to\\s+",
        "^\\s*i would like you to\\s+",
        "^\\s*i was wondering if\\s+"
    };

    private static final String[] FILLER_WORDS = {
        "basically", "essentially", "literally", "actually"
    };

    private static final String[] CLOSING_LOW = {
        "\\bI hope this helps[.!]*",
        "\\bthanks in advance[.!]*",
        "\\bthank you for your time[.!]*"
    };

    private static final String[] CLOSING_MEDIUM = {
        "\\bplease let me know[^.]*[.!]*",
        "\\bfeel free to ask[^.]*[.!]*",
        "\\bdon'?t hesitate to (ask|contact)[^.]*[.!]*",
        "\\blet me know if you have any (questions|concerns|issues)[^.]*[.!]*",
        "\\bif you have any (questions|concerns|issues)[^.]*[.!]*"
    };

    private static final String[] CLOSING_HIGH = {
        "\\blooking forward to your (response|reply|feedback)[^.]*[.!]*",
        "\\bbest regards[^.]*[.!]*",
        "\\bkind regards[^.]*[.!]*",
        "\\bhope that (makes sense|helps|clarifies)[^.]*[.!]*"
    };

    @Override public String getRuleId()      { return "fillerRemoval"; }
    @Override public String getRuleName()    { return "Filler Removal"; }
    @Override public String getRuleLevel()   { return "Level 1"; }
    @Override public String getDescription() { return "Removes greetings, polite openers, mid-text fillers, and closing remarks"; }

    @Override
    public StepResult apply(String inputText, RuleConfig config) {
        if (inputText == null) inputText = "";
        int tokensBefore = TokenCounter.count(inputText);

        int aggressiveness = config.getIntParam("aggressiveness", 50);
        String tier = aggressiveness <= 30 ? "LOW" : aggressiveness <= 70 ? "MEDIUM" : "HIGH";

        List<String> changes = new ArrayList<>();
        AtomicBoolean shouldCapitalize = new AtomicBoolean(startsOutsideProtectedText(inputText));
        String result = ProtectedTextProcessor.transformOutsideProtectedText(
                inputText,
                segment -> cleanUnprotectedText(segment, tier, changes, shouldCapitalize.getAndSet(false))
        );

        if (changes.isEmpty()) {
            changes.add("[aggressiveness=" + tier + "] 未检测到可删除的填充语");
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
        step.setChanges(changes);
        return step;
    }

    private boolean startsOutsideProtectedText(String inputText) {
        List<ProtectedTextProcessor.Segment> segments = ProtectedTextProcessor.splitIntoSegments(inputText);
        return !segments.isEmpty() && !segments.get(0).isProtectedSegment();
    }

    private String cleanUnprotectedText(String text, String tier, List<String> changes, boolean capitalize) {
        String result = text;

        boolean progress = true;
        while (progress) {
            progress = false;

            for (String pat : PATTERNS_LOW) {
                String before = result;
                result = tryRemoveOpener(result, pat, tier, "删除强寒暄", changes);
                if (!result.equals(before)) progress = true;
            }

            if (!tier.equals("LOW")) {
                for (String pat : PATTERNS_MEDIUM) {
                    String before = result;
                    result = tryRemoveOpener(result, pat, tier, "删除软开头", changes);
                    if (!result.equals(before)) progress = true;
                }
            }

            if (tier.equals("HIGH")) {
                for (String pat : PATTERNS_HIGH_OPENERS) {
                    String before = result;
                    result = tryRemoveOpener(result, pat, tier, "删除软开头", changes);
                    if (!result.equals(before)) progress = true;
                }
            }
        }

        if (tier.equals("HIGH")) {
            for (String filler : FILLER_WORDS) {
                Pattern p = Pattern.compile(
                    "(?<=\\s)" + Pattern.quote(filler) + "(?=\\s)",
                    Pattern.CASE_INSENSITIVE
                );
                Matcher m = p.matcher(result);
                if (m.find()) {
                    result = m.replaceAll("").replaceAll("[ ]{2,}", " ").strip();
                    changes.add("[aggressiveness=" + tier + "] 删除 filler 词: '" + filler + "'");
                }
            }
        }

        List<String> activeClosing = new ArrayList<>();
        for (String p : CLOSING_LOW) activeClosing.add(p);
        if (!tier.equals("LOW")) {
            for (String p : CLOSING_MEDIUM) activeClosing.add(p);
        }
        if (tier.equals("HIGH")) {
            for (String p : CLOSING_HIGH) activeClosing.add(p);
        }

        for (String patternStr : activeClosing) {
            Pattern p = Pattern.compile(patternStr, Pattern.CASE_INSENSITIVE);
            Matcher m = p.matcher(result);
            String replaced = p.matcher(result).replaceAll("").strip();
            if (!replaced.equals(result.strip())) {
                String removed = m.reset().results()
                        .map(mr -> mr.group().strip())
                        .findFirst()
                        .orElse(patternStr);
                changes.add("[aggressiveness=" + tier + "] 删除结尾套话: '" + removed + "'");
                result = replaced;
            }
        }

        result = result.replaceAll("[ \\t]{2,}", " ").strip();

        if (capitalize && !result.isEmpty()) {
            result = Character.toUpperCase(result.charAt(0)) + result.substring(1);
        }

        return result;
    }

    private String tryRemoveOpener(String text, String patStr, String tier,
                                   String label, List<String> changes) {
        Pattern p = Pattern.compile(patStr, Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(text);
        if (m.find()) {
            String removed = m.group().strip();
            String updated = m.replaceFirst("").stripLeading();
            if (!removed.isEmpty()) {
                changes.add("[aggressiveness=" + tier + "] " + label + ": '" + removed + "'");
            }
            return updated;
        }
        return text;
    }
}
