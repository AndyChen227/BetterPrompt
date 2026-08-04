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
     * 切分契约的驱动样本:中英混合、连续终止符(？！ / !! / ?!)、落单终止符、
     * U+3000 全角空格、NBSP(U+00A0)、常规空格及其组合、纯空白、无终止符结尾。
     *
     * 空白字符一律写成 \\uXXXX 转义:U+3000 / U+00A0 / 常规空格肉眼不可分辨,
     * 写成字面量就没人读得出某个样本到底在覆盖哪种空白 —— 而这两轮回归恰恰
     * 就出在"哪几种字符算空白"上。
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
            // NBSP(U+00A0)—— Character.isWhitespace 不认它,故它不是边界空白
            "a b。",
            " 开头是不断行空格！",
            // U+3000 / NBSP / 常规空格的组合,含中英混合
            "　Hello 世界。　Second sentence.　",
            " 　 mixed leading。normal trailing 　 ",
            " 　混合空白。　 ",
            "前面NBSP 后面全角　。English tail　",
            // 纯空白
            "   \t  ",
            " ",
            "\n\n",
            "　 　",
            "\t　 ",
            " ",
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

    // ── splitTrimmed 契约:只削边界空白,削干净 ─────────────────

    /**
     * splitTrimmed() 的契约,两条同时成立:
     *
     *   (C1) 无残留 —— 每个元素非空,且首尾字符都不是边界空白
     *   (C2) 只削不改 —— 对 split() 的每个片段按同一空白定义削去首尾空白,
     *        非空结果按顺序恰好等于 splitTrimmed();把削掉的空白原位补回
     *        即可逐字符还原原文
     *
     * 【为什么定这两条】split() 的守恒不变量只管"切分本身不丢字",管不到
     * splitTrimmed() —— 上一轮的 CJK 丢字和这一轮的 U+3000 重复是同一类
     * 问题(切分不守恒)走的两条路径。C2 是 split() 守恒不变量在 trim 这条
     * 路径上的对应物:允许删掉的只有边界空白,别的一个字符都不许动,防"丢失"。
     * C1 防"重复":调用方(各规则的 preserveBoundaryWhitespace)会先按
     * Character.isWhitespace 摘出原文首尾空白、再拼回句子列表前后;只要
     * splitTrimmed 留下了任何按该定义算空白的首尾字符,那截空白就会被写出
     * 两份 —— 这正是 "　今天天气很好。" 变成 "　　今天天气很好。"
     * 的机制。
     *
     * 【为什么本测试自己扫一遍边界而不复用实现的方法】断言必须锚在调用方的
     * 空白定义上,而不是锚在被测实现碰巧选了什么。下面这段扫描是照抄各规则
     * preserveBoundaryWhitespace 的 Character.isWhitespace 循环写的:若哪天
     * SentenceSplitter 单方面改了空白定义、与调用方重新分叉,这条测试就该红。
     */
    private static void assertSplitTrimmedContract(String input) {
        List<String> segments = SentenceSplitter.split(input);

        List<String> expected = new ArrayList<>();
        StringBuilder restored = new StringBuilder();
        for (String segment : segments) {
            int start = 0;
            int end = segment.length();
            while (start < end && Character.isWhitespace(segment.charAt(start))) {
                start++;
            }
            while (end > start && Character.isWhitespace(segment.charAt(end - 1))) {
                end--;
            }

            String core = segment.substring(start, end);
            if (!core.isEmpty()) {
                expected.add(core);
            }
            // 削掉的空白原位补回 —— 逐字符还原
            restored.append(segment, 0, start).append(core).append(segment, end, segment.length());
        }

        // (C2) 只削不改
        assertThat(SentenceSplitter.splitTrimmed(input))
                .as("splitTrimmed(%s) 只应削去每个片段的边界空白", debug(input))
                .isEqualTo(expected);
        assertThat(restored.toString())
                .as("把 splitTrimmed 削掉的空白补回,必须还原 %s", debug(input))
                .isEqualTo(input);

        // (C1) 无残留
        for (String sentence : SentenceSplitter.splitTrimmed(input)) {
            assertThat(sentence)
                    .as("splitTrimmed(%s) 不应返回空元素", debug(input))
                    .isNotEmpty();
            assertThat(Character.isWhitespace(sentence.charAt(0)))
                    .as("splitTrimmed(%s) 的元素 %s 首字符仍是边界空白", debug(input), debug(sentence))
                    .isFalse();
            assertThat(Character.isWhitespace(sentence.charAt(sentence.length() - 1)))
                    .as("splitTrimmed(%s) 的元素 %s 尾字符仍是边界空白", debug(input), debug(sentence))
                    .isFalse();
        }
    }

    @Test
    void splitTrimmedOnlyStripsBoundaryWhitespaceAndStripsItCompletely() {
        for (String input : CONSERVATION_SAMPLES) {
            assertSplitTrimmedContract(input);
        }
    }

    /**
     * 直接钉住重复的发生路径:复刻各规则 preserveBoundaryWhitespace 的做法
     * —— 摘出原文首尾空白、句子列表拼回中间、再把空白补回两端。若
     * splitTrimmed 与该处的空白定义分叉,这里会立刻多出一份空白。
     *
     * 修复前 "　今天天气很好。" 在这条路径上会得到 "　　今天天气很好。"。
     *
     * 断言的是"首尾空白段与原文逐字符相同",不是整串相等:规则用单空格
     * join 句子,句间空白本来就会被归一(这是规则既有的、与本次无关的行为),
     * 整串相等会把那个无关行为也钉死。首尾空白段正是重复发生的位置。
     */
    @Test
    void boundaryWhitespaceRoundTripDoesNotDuplicateWhitespace() {
        String[] inputs = {
                "　今天天气很好。",
                "　　你好。世界！",
                "　Hello 世界。　Second sentence.　",
                " 　 mixed leading。normal trailing 　 ",
                "   leading and trailing   ",
                " 开头是不断行空格！",
        };

        for (String input : inputs) {
            String rebuilt = rebuildLikeRules(input);
            assertThat(leadingWhitespaceOf(rebuilt))
                    .as("%s 拼回后首部空白被写了两份:%s", debug(input), debug(leadingWhitespaceOf(rebuilt)))
                    .isEqualTo(leadingWhitespaceOf(input));
            assertThat(trailingWhitespaceOf(rebuilt))
                    .as("%s 拼回后尾部空白被写了两份:%s", debug(input), debug(trailingWhitespaceOf(rebuilt)))
                    .isEqualTo(trailingWhitespaceOf(input));
        }

        // 单句输入没有句间 join,可以直接整串比对
        assertThat(rebuildLikeRules("　今天天气很好。")).isEqualTo("　今天天气很好。");
    }

    private static String leadingWhitespaceOf(String text) {
        int end = 0;
        while (end < text.length() && Character.isWhitespace(text.charAt(end))) {
            end++;
        }
        return text.substring(0, end);
    }

    private static String trailingWhitespaceOf(String text) {
        int start = text.length();
        while (start > 0 && Character.isWhitespace(text.charAt(start - 1))) {
            start--;
        }
        return text.substring(start);
    }

    /** 照抄各规则 preserveBoundaryWhitespace 的边界扫描 + 单空格 join。 */
    private static String rebuildLikeRules(String input) {
        int leadingEnd = 0;
        while (leadingEnd < input.length() && Character.isWhitespace(input.charAt(leadingEnd))) {
            leadingEnd++;
        }

        int trailingStart = input.length();
        while (trailingStart > leadingEnd && Character.isWhitespace(input.charAt(trailingStart - 1))) {
            trailingStart--;
        }

        String middle = String.join(" ", SentenceSplitter.splitTrimmed(input));
        return input.substring(0, leadingEnd) + middle + input.substring(trailingStart);
    }

    /**
     * U+3000 是边界空白(被削),NBSP 不是(留在句内)—— 两者与
     * Character.isWhitespace 的判定一致,这正是契约要求的"同一套定义"。
     */
    @Test
    void fullWidthSpaceIsBoundaryWhitespaceWhileNbspIsNot() {
        assertThat(SentenceSplitter.isBoundaryWhitespace('　')).isTrue();
        assertThat(SentenceSplitter.isBoundaryWhitespace(' ')).isTrue();
        assertThat(SentenceSplitter.isBoundaryWhitespace('\t')).isTrue();
        assertThat(SentenceSplitter.isBoundaryWhitespace(' ')).isFalse();

        assertThat(SentenceSplitter.splitTrimmed("　今天天气很好。")).containsExactly("今天天气很好。");
        assertThat(SentenceSplitter.splitTrimmed("第一句。　第二句。"))
                .containsExactly("第一句。", "第二句。");
        assertThat(SentenceSplitter.splitTrimmed(" 　 mixed leading。normal trailing 　 "))
                .containsExactly("mixed leading。", "normal trailing");

        // NBSP 不是边界空白:首尾的它必须原样留着,否则调用方补不回来
        assertThat(SentenceSplitter.splitTrimmed(" 开头是不断行空格！"))
                .containsExactly(" 开头是不断行空格！");
        assertThat(SentenceSplitter.splitTrimmed(" 　混合空白。　 "))
                .containsExactly(" 　混合空白。", " ");
        assertThat(SentenceSplitter.splitTrimmed("a b。")).containsExactly("a b。");
    }

    // ── 终止符谓词 ─────────────────────────────────────────────

    /**
     * isTerminator 是"什么算句子终止符"的唯一定义,调用方(如
     * SentenceBudgetRule 的省略号拼接)靠它避免手写第二套 ASCII-only 字面量。
     *
     * 半角 .!? 与全角 。！？； 都算;易被误判为终止符的近邻字符不算 ——
     * 逗号/顿号/冒号(中英各一套)、省略号 …、句点的形近字符。
     */
    @Test
    void isTerminatorCoversBothHalfWidthAndFullWidthTerminators() {
        for (char c : ".!?。！？；".toCharArray()) {
            assertThat(SentenceSplitter.isTerminator(c))
                    .as("%s 应是终止符", debug(String.valueOf(c)))
                    .isTrue();
        }

        for (char c : ",;:'\"()、，：…·—\n\t a中".toCharArray()) {
            assertThat(SentenceSplitter.isTerminator(c))
                    .as("%s 不应是终止符", debug(String.valueOf(c)))
                    .isFalse();
        }

        // 半角分号不是终止符,全角分号是 —— 这不对称是 TERMINATORS 的既有定义,
        // 钉住它以免有人"顺手对齐"而悄悄改变分句粒度
        assertThat(SentenceSplitter.isTerminator(';')).isFalse();
        assertThat(SentenceSplitter.isTerminator('；')).isTrue();
    }

    /**
     * 谓词必须与 SENTENCE_PATTERN 同源:凡 isTerminator 为真的字符,
     * 单独成串时应被 split 当作落单终止符段整体保留;为假的字符则应
     * 与相邻正文归为一句。任一方向分叉,这条就该红。
     */
    @Test
    void isTerminatorAgreesWithHowSplitActuallyBreaks() {
        String[] candidates = {
                ".", "!", "?", "。", "！", "？", "；",
                ";", ",", "，", "、", ":", "：", "…", "a", "中", " ", "　"
        };

        for (String candidate : candidates) {
            char c = candidate.charAt(0);
            List<String> sentences = SentenceSplitter.split("前" + candidate + "后");

            if (SentenceSplitter.isTerminator(c)) {
                assertThat(sentences)
                        .as("%s 是终止符,应在此处断句", debug(candidate))
                        .containsExactly("前" + candidate, "后");
            } else {
                assertThat(sentences)
                        .as("%s 不是终止符,不应断句", debug(candidate))
                        .containsExactly("前" + candidate + "后");
            }
        }
    }

    @Test
    void mixedChineseEnglishAndWhitespaceKindsAreSplitAndStripped() {
        assertThat(SentenceSplitter.splitTrimmed("　Hello 世界。　Second sentence.　"))
                .containsExactly("Hello 世界。", "Second sentence.");
        assertThat(SentenceSplitter.splitTrimmed("前面NBSP 后面全角　。English tail　"))
                .containsExactly("前面NBSP 后面全角　。", "English tail");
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

    /**
     * 同理钉住 splitTrimmed 被替换掉的旧实现:String.trim() 只削 <= U+0020,
     * 不认 U+3000,于是全角空格留在句首 —— 而调用方认它是边界空白、会再补
     * 写一份。这是 (C1) 无残留 契约的由来。
     */
    private static List<String> supersededTrimmedSplit(String text) {
        List<String> result = new ArrayList<>();
        for (String sentence : SentenceSplitter.split(text)) {
            String trimmed = sentence.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    @Test
    void supersededTrimLeftFullWidthSpaceInPlaceWhichIsWhyTheContractExists() {
        assertThat(supersededTrimmedSplit("　今天天气很好。"))
                .containsExactly("　今天天气很好。");
        assertThat(supersededTrimmedSplit("　")).containsExactly("　");

        assertThat(SentenceSplitter.splitTrimmed("　今天天气很好。"))
                .containsExactly("今天天气很好。");
        assertThat(SentenceSplitter.splitTrimmed("　")).isEmpty();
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

        assertThat(SentenceSplitter.split("　 　")).containsExactly("　 　");
        assertThat(SentenceSplitter.splitTrimmed("　 　")).isEmpty();
        assertThat(SentenceSplitter.splitTrimmed("\t　 ")).isEmpty();

        // NBSP 不是边界空白,纯 NBSP 输入不算空白句,必须保留
        assertThat(SentenceSplitter.splitTrimmed(" ")).containsExactly(" ");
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
