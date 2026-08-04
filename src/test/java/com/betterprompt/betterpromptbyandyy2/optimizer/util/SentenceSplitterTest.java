package com.betterprompt.betterpromptbyandyy2.optimizer.util;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class SentenceSplitterTest {

    /** 旧版 5 条规则内联的分句正则 —— 纯英文输入下新实现必须与它逐字符一致。 */
    private static final Pattern LEGACY_SENTENCE_PATTERN = Pattern.compile("[^.!?]+[.!?]?");

    private static List<String> legacySplit(String text) {
        List<String> sentences = new ArrayList<>();
        Matcher matcher = LEGACY_SENTENCE_PATTERN.matcher(text);
        while (matcher.find()) {
            sentences.add(matcher.group());
        }
        return sentences;
    }

    // ── 纯英文:与旧行为逐字符一致 ─────────────────────────────

    @Test
    void pureEnglishMatchesLegacyRegexExactly() {
        String[] inputs = {
                "Write a poem about the sea. Keep it short! Why not?",
                "Hello world",
                "One sentence.",
                "Multiple   spaces.  And tabs\there. Done!",
                "Trailing text without terminator",
                "Ends with question?",
                "Hi!! Bye.",
                "   leading and trailing   "
        };

        for (String input : inputs) {
            assertThat(SentenceSplitter.split(input))
                    .as("split(%s) 应与旧正则一致", input)
                    .isEqualTo(legacySplit(input));
        }
    }

    @Test
    void pureEnglishPreservesContentAndTerminator() {
        List<String> sentences = SentenceSplitter.split("First one. Second one! Third one?");

        assertThat(sentences).containsExactly("First one.", " Second one!", " Third one?");
    }

    // ── 纯中文 ─────────────────────────────────────────────────

    @Test
    void pureChineseIsSplitOnFullWidthTerminators() {
        List<String> sentences = SentenceSplitter.split("今天天气很好。我们出去玩吧！好不好？");

        assertThat(sentences).containsExactly("今天天气很好。", "我们出去玩吧！", "好不好？");
    }

    @Test
    void fullWidthSemicolonIsATerminator() {
        List<String> sentences = SentenceSplitter.split("第一条要求；第二条要求；第三条要求。");

        assertThat(sentences).containsExactly("第一条要求；", "第二条要求；", "第三条要求。");
    }

    // ── 中英混合 ───────────────────────────────────────────────

    @Test
    void mixedChineseAndEnglishSplitsOnBothTerminatorSets() {
        List<String> sentences = SentenceSplitter.splitTrimmed(
                "请翻译这句话。Translate this sentence carefully. 输出保持简洁！Keep it short?");

        assertThat(sentences).containsExactly(
                "请翻译这句话。",
                "Translate this sentence carefully.",
                "输出保持简洁！",
                "Keep it short?");
    }

    // ── 无终止符结尾 ───────────────────────────────────────────

    @Test
    void textWithoutTrailingTerminatorKeepsLastSentence() {
        assertThat(SentenceSplitter.split("写一首关于大海的诗")).containsExactly("写一首关于大海的诗");
        assertThat(SentenceSplitter.split("第一句。然后没有结尾")).containsExactly("第一句。", "然后没有结尾");
        assertThat(SentenceSplitter.split("Hello world")).containsExactly("Hello world");
    }

    // ── 连续标点:保持旧正则的丢弃行为 ─────────────────────────

    @Test
    void consecutiveTerminatorsKeepOnlyTheFirstLikeLegacyBehavior() {
        assertThat(SentenceSplitter.splitTrimmed("真的吗？！Really?! Sure."))
                .containsExactly("真的吗？", "Really?", "Sure.");
        assertThat(SentenceSplitter.split("Hi!! Bye."))
                .isEqualTo(legacySplit("Hi!! Bye."));
    }

    // ── 空输入 / 空白输入 ──────────────────────────────────────

    @Test
    void nullAndEmptyInputReturnEmptyList() {
        assertThat(SentenceSplitter.split(null)).isEmpty();
        assertThat(SentenceSplitter.split("")).isEmpty();
        assertThat(SentenceSplitter.splitTrimmed(null)).isEmpty();
        assertThat(SentenceSplitter.splitTrimmed("")).isEmpty();
    }

    @Test
    void whitespaceOnlyInputMatchesLegacyForSplitAndIsEmptyForTrimmed() {
        assertThat(SentenceSplitter.split("   \t  ")).isEqualTo(legacySplit("   \t  "));
        assertThat(SentenceSplitter.splitTrimmed("   \t  ")).isEmpty();
    }

}
