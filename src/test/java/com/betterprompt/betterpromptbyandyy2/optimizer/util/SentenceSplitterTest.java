package com.betterprompt.betterpromptbyandyy2.optimizer.util;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class SentenceSplitterTest {

    /** 旧版 5 条规则内联的分句正则 —— 仅在下面明确列出的场景里仍作为对照基线。 */
    private static final Pattern LEGACY_SENTENCE_PATTERN = Pattern.compile("[^.!?]+[.!?]?");

    private static List<String> legacySplit(String text) {
        List<String> sentences = new ArrayList<>();
        Matcher matcher = LEGACY_SENTENCE_PATTERN.matcher(text);
        while (matcher.find()) {
            sentences.add(matcher.group());
        }
        return sentences;
    }

    /**
     * 守恒不变量的驱动样本:中英混合、连续终止符(？！ / !! / ?!)、
     * 落单终止符、U+3000 全角空格、NBSP、纯空白、无终止符结尾。
     */
    private static final String[] CONSERVATION_SAMPLES = {
            // 中英混合
            "请翻译这句话。Translate this sentence carefully. 输出保持简洁！Keep it short?",
            "今天天气很好。我们出去玩吧！好不好？",
            "Write a poem about the sea. Keep it short! Why not?",
            // 连续终止符
            "真的吗？！",
            "真的吗？！Really?! Sure.",
            "Hi!! Bye.",
            "结束了。。。",
            // 落单 / 纯终止符
            "？！",
            "？！开头就是标点。",
            "...",
            "。",
            "!?。！？；",
            // U+3000 全角空格
            "　今天天气很好。",
            "　　你好。世界！",
            "第一句。　第二句。",
            "　",
            // NBSP
            "a b。",
            " 开头是不断行空格！",
            // 纯空白
            "   \t  ",
            " ",
            "\n\n",
            // 无终止符结尾
            "写一首关于大海的诗",
            "第一句。然后没有结尾",
            "Hello world",
            "   leading and trailing   ",
            // 边界
            "",
    };

    // ── 守恒不变量:切分不丢任何字符 ───────────────────────────

    @Test
    void splitNeverLosesAnyCharacter() {
        for (String input : CONSERVATION_SAMPLES) {
            assertThat(String.join("", SentenceSplitter.split(input)))
                    .as("join(split(%s)) 必须逐字符还原原文", debug(input))
                    .isEqualTo(input);
        }
    }

    @Test
    void splitSegmentsAreContiguousNonEmptySlices() {
        for (String input : CONSERVATION_SAMPLES) {
            assertThat(SentenceSplitter.split(input))
                    .as("split(%s) 不应产生空片段", debug(input))
                    .allSatisfy(sentence -> assertThat(sentence).isNotEmpty());
        }
    }

    // ── 与旧正则的关系:契约已变更 ─────────────────────────────

    /**
     * 契约变更说明(不是实现迁就旧行为,是契约经论证后变更):
     *
     * 旧正则 "[^.!?]+[.!?]?" 要求每句至少含一个非终止符,因此落单的
     * 终止符匹配不上就被静默丢弃。在纯英文语境里这几乎无害(连续 "!!"
     * 罕见),当初为向后兼容刻意保留了它;但工具适用范围扩展到中文之后
     * 该判断不再成立 —— "？！" 在中文里是常见组合,丢弃即数据丢失。
     *
     * 于是契约主动改为守恒:连续终止符整体归并到前一句。这条测试因而
     * 只在"不含连续/落单终止符"的输入上继续以旧正则为基线;连续终止符
     * 的输入已在 consecutiveTerminatorsAreMergedIntoPrecedingSentence
     * 里按新契约断言,与旧正则必然不同。
     */
    @Test
    void inputsWithoutConsecutiveTerminatorsStillMatchLegacyRegex() {
        String[] inputs = {
                "Write a poem about the sea. Keep it short! Why not?",
                "Hello world",
                "One sentence.",
                "Multiple   spaces.  And tabs\there. Done!",
                "Trailing text without terminator",
                "Ends with question?",
                "   leading and trailing   ",
                "   \t  "
        };

        for (String input : inputs) {
            assertThat(SentenceSplitter.split(input))
                    .as("split(%s) 在无连续终止符时仍与旧正则一致", debug(input))
                    .isEqualTo(legacySplit(input));
        }
    }

    /**
     * 用旧正则的"每句至少一个非终止符"写法,但终止符集合已扩到全角 ——
     * 即 v1.9.0 引入 CJK 支持时的那版 SentenceSplitter 正则。
     */
    private static final Pattern SUPERSEDED_CJK_PATTERN = Pattern.compile("[^.!?。！？；]+[.!?。！？；]?");

    private static List<String> supersededSplit(String text) {
        List<String> sentences = new ArrayList<>();
        Matcher matcher = SUPERSEDED_CJK_PATTERN.matcher(text);
        while (matcher.find()) {
            sentences.add(matcher.group());
        }
        return sentences;
    }

    /**
     * 记录被替换掉的两版旧行为,防止有人"顺手改回去"而不自知,同时钉住
     * 这次回归的确切来源:
     *
     *   - 旧的纯 ASCII 正则本来就会丢连续的 "!!",但它根本不认全角终止符,
     *     所以 "真的吗？！" 在它眼里是一整句、反而不丢字;
     *   - 真正的 CJK 数据丢失是 v1.9.0 把终止符集合扩到全角、却沿用
     *     "每句至少一个非终止符"写法时引入的 —— 也就是本次修复的对象。
     */
    @Test
    void supersededPatternsLoseCharactersWhichIsWhyTheContractChanged() {
        assertThat(String.join("", legacySplit("Hi!! Bye."))).isEqualTo("Hi! Bye.");
        assertThat(String.join("", legacySplit("真的吗？！"))).isEqualTo("真的吗？！");

        assertThat(String.join("", supersededSplit("真的吗？！"))).isEqualTo("真的吗？");
        assertThat(supersededSplit("？！")).isEmpty();
    }

    // ── 连续终止符:新契约 = 归并到前一句 ─────────────────────

    @Test
    void consecutiveTerminatorsAreMergedIntoPrecedingSentence() {
        assertThat(SentenceSplitter.split("真的吗？！")).containsExactly("真的吗？！");
        assertThat(SentenceSplitter.split("Hi!! Bye.")).containsExactly("Hi!!", " Bye.");
        assertThat(SentenceSplitter.split("结束了。。。")).containsExactly("结束了。。。");
        assertThat(SentenceSplitter.splitTrimmed("真的吗？！Really?! Sure."))
                .containsExactly("真的吗？！", "Really?!", "Sure.");
    }

    @Test
    void leadingOrStandaloneTerminatorsFormTheirOwnSegment() {
        assertThat(SentenceSplitter.split("？！")).containsExactly("？！");
        assertThat(SentenceSplitter.split("？！开头就是标点。")).containsExactly("？！", "开头就是标点。");
        assertThat(SentenceSplitter.split("...")).containsExactly("...");
        assertThat(SentenceSplitter.split("。")).containsExactly("。");
    }

    // ── 纯英文 ─────────────────────────────────────────────────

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

    // ── 空输入 / 空白输入 ──────────────────────────────────────

    @Test
    void nullAndEmptyInputReturnEmptyList() {
        assertThat(SentenceSplitter.split(null)).isEmpty();
        assertThat(SentenceSplitter.split("")).isEmpty();
        assertThat(SentenceSplitter.splitTrimmed(null)).isEmpty();
        assertThat(SentenceSplitter.splitTrimmed("")).isEmpty();
    }

    @Test
    void whitespaceOnlyInputStaysWholeForSplitAndIsEmptyForTrimmed() {
        assertThat(SentenceSplitter.split("   \t  ")).containsExactly("   \t  ");
        assertThat(SentenceSplitter.splitTrimmed("   \t  ")).isEmpty();
    }

    /** 把不可见字符转成可读形式,断言失败时能直接看出是哪个空白character。 */
    private static String debug(String text) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c < 0x20 || c == 0x00A0 || c == 0x3000) {
                sb.append(String.format("<U+%04X>", (int) c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

}
