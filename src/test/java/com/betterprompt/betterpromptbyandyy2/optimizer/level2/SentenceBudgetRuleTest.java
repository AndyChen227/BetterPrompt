package com.betterprompt.betterpromptbyandyy2.optimizer.level2;

import com.betterprompt.betterpromptbyandyy2.model.RuleConfig;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SentenceBudgetRule 接入 SentenceSplitter 后的行为契约。
 *
 * 本规则曾内联两套 ASCII-only 的终止符判定 —— 分句正则 "[^.!?]+[.!?]?"
 * 与省略号拼接处手写的 endsWith(".")/("?")/("!")。前者让整段中文永远被数成
 * 一句、规则对中文完全失效;后者让中文截断拼成「第三句。...」而英文拼成
 * 「Third. ...」,同一条规则在两种语言下输出形态不一致。两处现已统一收敛到
 * SentenceSplitter(splitTrimmed / isTerminator),本测试守住这次收敛。
 *
 * 注意本规则默认关闭(frontend 与 DefaultRuleConfigs 均 enabled=false),
 * benchmark 跑不到它 —— 这里是它唯一的行为防线。
 */
class SentenceBudgetRuleTest {

    private final SentenceBudgetRule rule = new SentenceBudgetRule();

    // ── 分句同源:中文不再被数成一句 ───────────────────────────

    /**
     * 本轮修复的核心。内联 ASCII 正则时代,纯中文不含 .!? ,整段被数成 1 句,
     * 这条规则对中文完全失效(永不截断)。若有人把 :23 改回内联正则,这条变红。
     */
    @Test
    void pureChineseIsCountedPerFullWidthTerminatorAndTruncated() {
        assertThat(rule.apply("第一句。第二句！第三句？第四句。", config(3)).getOutputText())
                .isEqualTo("第一句。 第二句！ 第三句？ ...");
    }

    @Test
    void mixedChineseAndEnglishCountsBothTerminatorSets() {
        assertThat(rule.apply(
                "请翻译这句话。Translate carefully. 输出保持简洁！Keep it short?", config(3)).getOutputText())
                .isEqualTo("请翻译这句话。 Translate carefully. 输出保持简洁！ ...");
    }

    /**
     * 全角分号是 TERMINATORS 里最"非典型"的成员(半角 ; 并不算),
     * 也是本次唯一被扩宽的行为面 —— 它既参与计数,也参与"是否已收尾"。
     */
    @Test
    void fullWidthSemicolonParticipatesInCountingAndClosing() {
        assertThat(rule.apply(
                "第一条要求；第二条要求；第三条要求；第四条要求。", config(3)).getOutputText())
                .isEqualTo("第一条要求； 第二条要求； 第三条要求； ...");
    }

    /**
     * 连续终止符归并到前一句(SentenceSplitter 的守恒契约),句数随之确定。
     * 旧 ASCII 正则会静默丢弃落单终止符,"？！" 在中文里是常见组合 ——
     * 这条钉住那个 quirk 不会回来。
     */
    @Test
    void consecutiveTerminatorsAreMergedIntoOneSentence() {
        assertThat(rule.apply("真的吗？！第二句。第三句。第四句。", config(3)).getOutputText())
                .isEqualTo("真的吗？！ 第二句。 第三句。 ...");
        assertThat(rule.apply("真的吗？！第二句。第三句。第四句。", config(3)).getChanges())
                .containsExactly("[sentenceBudget] 保留前 3 句 (原 4 句)");
    }

    // ── 终止符判定同源:中英省略号形态一致 ─────────────────────

    /**
     * 【本轮改动的唯一断言点】省略号拼接的终止符集合必须与分句同源。
     *
     * 拼接分支的语义是"末句已收尾就让 ... 自成一段(补空格),没收尾就直接
     * 黏在残句后面"。手写 endsWith(".")/("?")/("!") 只认半角,于是中文截断
     * 永远走 else 分支 —— 明明以「。」正常收尾,却被拼成「第三句。...」。
     *
     * 因此断言两件事:中英各自的确切输出,以及两者的收尾形态相同。若有人把
     * SentenceSplitter.isTerminator 换回手写字面量,中文侧立刻变红。
     */
    @Test
    void ellipsisShapeIsIdenticalForChineseAndEnglish() {
        String english = rule.apply("First one. Second one. Third one. Fourth one.", config(3)).getOutputText();
        String chinese = rule.apply("第一句。第二句。第三句。第四句。", config(3)).getOutputText();

        assertThat(english).isEqualTo("First one. Second one. Third one. ...");
        assertThat(chinese).isEqualTo("第一句。 第二句。 第三句。 ...");

        // 形态同源:末句已收尾 => ... 自成一段,不因终止符是半角还是全角而分叉
        assertThat(ellipsisJoint(english))
                .as("英文截断的省略号接缝")
                .isEqualTo(" ...");
        assertThat(ellipsisJoint(chinese))
                .as("中文截断的省略号接缝必须与英文相同,否则终止符判定又分叉了")
                .isEqualTo(ellipsisJoint(english));
    }

    /** 全角终止符的每一种都要与半角同形,不只是「。」。 */
    @Test
    void everyFullWidthTerminatorClosesTheSentenceLikeItsHalfWidthPeer() {
        String[][] pairs = {
                {"第一句。第二句。第三句。第四句。", "第一句。 第二句。 第三句。 ..."},
                {"第一句！第二句！第三句！第四句！", "第一句！ 第二句！ 第三句！ ..."},
                {"第一句？第二句？第三句？第四句？", "第一句？ 第二句？ 第三句？ ..."},
                {"第一句；第二句；第三句；第四句；", "第一句； 第二句； 第三句； ..."},
        };

        for (String[] pair : pairs) {
            assertThat(rule.apply(pair[0], config(3)).getOutputText())
                    .as("%s 截断后应与英文同形(终止符 + \" ...\")", pair[0])
                    .isEqualTo(pair[1])
                    .endsWith(" ...");
        }
    }

    /** 省略号接缝:末尾 "..." 之前是否有分隔空格 —— 形态一致性的判定点。 */
    private static String ellipsisJoint(String truncated) {
        return truncated.endsWith(" ...") ? " ..." : "...";
    }

    // ── 不足额不改写:输出与输入逐字符相同 ─────────────────────

    /**
     * 句数未超预算时,规则不得改写任何字符 —— 包括 splitSentences 内部为计数
     * 做的 trim / 空白归一,那是计数用的中间量,绝不能写回输出。
     *
     * 特意含 U+3000 前导空白:String.trim() 与 \\s+ 都不认它,而
     * SentenceSplitter 认(Character.isWhitespace)。这处定义差异正是上一轮
     * 空白重复回归的来源,这里钉住它不会以"静默归一"的形式重新出现。
     */
    @Test
    void inputUnderBudgetIsReturnedCharacterForCharacter() {
        String[] inputs = {
                "One. Two.",
                "第一句。第二句。",
                "　第一句。第二句。",
                "第一句。　第二句。　",
                "   leading and trailing   ",
                "写一首关于大海的诗没有任何终止符",
                "First one. Second one! 恰好三句",
        };

        for (String input : inputs) {
            assertThat(rule.apply(input, config(3)).getOutputText())
                    .as("%s 未超预算,输出必须与输入逐字符相同", debug(input))
                    .isEqualTo(input);
        }
    }

    @Test
    void sentenceCountEqualToBudgetIsNotTruncated() {
        assertThat(rule.apply("第一句。第二句。第三句。", config(3)).getChanges())
                .containsExactly("[sentenceBudget] 句子数 3 ≤ maxSentences 3，无需截断");
    }

    // ── 边界输入 ───────────────────────────────────────────────

    /**
     * 纯终止符串 "..." 走 SentenceSplitter 的落单终止符分支,得 1 句;
     * 纯 U+3000 则走 splitSentences 的兜底分支(trim() 不认 U+3000 故非空,
     * 但 splitTrimmed 认、返回空列表)。两条路径都必须原样返回、不得抛异常。
     */
    @Test
    void emptyBlankAndTerminatorOnlyInputsAreReturnedUnchanged() {
        assertThat(rule.apply("", config(3)).getOutputText()).isEmpty();
        assertThat(rule.apply(null, config(3)).getOutputText()).isEmpty();
        assertThat(rule.apply("   ", config(3)).getOutputText()).isEqualTo("   ");
        assertThat(rule.apply("...", config(3)).getOutputText()).isEqualTo("...");
        assertThat(rule.apply("。。。", config(3)).getOutputText()).isEqualTo("。。。");
        assertThat(rule.apply("　", config(3)).getOutputText()).isEqualTo("　");

        assertThat(rule.apply("", config(3)).getChanges())
                .containsExactly("[sentenceBudget] 输入为空，无需处理");
    }

    // ── 参数防御 ───────────────────────────────────────────────

    /** maxSentences <= 0 回落到默认 3,中英一致。 */
    @Test
    void nonPositiveMaxSentencesFallsBackToDefault() {
        assertThat(rule.apply("第一句。第二句。第三句。第四句。", config(0)).getOutputText())
                .isEqualTo("第一句。 第二句。 第三句。 ...");
        assertThat(rule.apply("First one. Second one. Third one. Fourth one.", config(-1)).getOutputText())
                .isEqualTo("First one. Second one. Third one. ...");
    }

    @Test
    void missingMaxSentencesParamUsesDefault() {
        RuleConfig config = new RuleConfig();
        config.setEnabled(true);
        config.setParams(Map.of());

        assertThat(rule.apply("第一句。第二句。第三句。第四句。", config).getOutputText())
                .isEqualTo("第一句。 第二句。 第三句。 ...");
    }

    private RuleConfig config(int maxSentences) {
        RuleConfig config = new RuleConfig();
        config.setEnabled(true);
        config.setParams(Map.of("maxSentences", maxSentences));
        return config;
    }

    /** 把不可见字符转成可读形式,断言失败时能直接看出是哪种空白。 */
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
