package com.betterprompt.betterpromptbyandyy2.optimizer.level1;

import com.betterprompt.betterpromptbyandyy2.model.RuleConfig;
import com.betterprompt.betterpromptbyandyy2.model.StepResult;
import com.betterprompt.betterpromptbyandyy2.optimizer.Rule;
import com.betterprompt.betterpromptbyandyy2.optimizer.TokenCounter;
import com.betterprompt.betterpromptbyandyy2.optimizer.util.ProtectedTextProcessor;
import com.betterprompt.betterpromptbyandyy2.optimizer.util.SentenceSplitter;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 中文社交客套清理规则 —— BetterPrompt 双语支持的第一步(Level 1)。
 *
 * 【当前实现】
 *   规则入口先做"语言门控":若输入不含 CJK 汉字(一-鿿)则直接
 *   no-op 返回,保证纯英文 prompt 不受任何影响。含中文时按 aggressiveness
 *   参数映射的 LOW/MID/HIGH 三档累积清理:
 *     LOW  —— 独立客套(自谦 + 独立开场 + 结尾谢意)
 *     MID  —— LOW + 句首礼貌前缀(请/麻烦/劳驾/帮我)
 *     HIGH —— MID + 礼貌包裹壳(你可以X吗、能不能X 等,只拆壳保留 X 本身)
 *   与英文 FillerRemovalRule 共用 ProtectedTextProcessor 安全层,fenced
 *   code / inline code / quoted 段完全不受影响。删除后再做最小化的残余
 *   标点清理,避免出现孤立的全角逗号或多余空白。
 *
 * 【绝对不删清单】
 *   见 PROTECTED_SUBSTRINGS —— 用户明确指出这些短语承载技能/知识状态或
 *   指令意图,即使表面像客套,规则命中时也必须放弃删除。当前所有删除模式
 *   都是字面短语,与清单无重叠;保留这个显式校验作为未来新增模式时的兜底。
 *
 * 【未来升级方向】
 *   - 引入基于句法/依存分析的"独立客套"判定,不再依赖标点边界启发式
 *   - 用小型分类模型(而非静态短语表)覆盖更多"礼貌壳"变体
 *   - 结合 TaskAnalyzer 结果动态调整档位(如 CODING 类默认 HIGH)
 *   - 支持繁体中文与常见拼写变体的归一化
 *   - 与英文 FillerRemovalRule 合并为统一的多语社交客套清理入口
 */
public class ChineseFillerRemovalRule implements Rule {

    /** 只要含一个 CJK 汉字就算中文输入 —— 用于第一步语言门控。 */
    private static final Pattern HAS_CHINESE = Pattern.compile("[\\u4e00-\\u9fff]");

    /**
     * 绝对不删清单:即使某个删除模式命中,若命中片段与清单短语存在包含关系,
     * 一律放弃删除。当前实现的删除模式都是字面短语,不会与本清单重叠;
     * 保留常量与 overlapsProtected() 校验,是为将来扩展删除模式时兜底。
     */
    private static final String[] PROTECTED_SUBSTRINGS = {
        "我不会", "我不太懂", "我对这个知识点完全不熟悉", "我学的是",
        "不要给我答案", "先不要给我思路和代码", "提示我一下",
        "先自己想一想", "配合图片", "一步一步", "给我思路和公式"
    };

    // ── 通用边界字符集 ─────────────────────────────────────────
    // 中文和半角标点、常见分句符与空白;供各删除模式的"分句边界"判断复用。
    // \s 不认全角空格 U+3000，而中文常见的"　　首行缩进"正是它 —— 缩进一出现，
    // 句首礼貌前缀就匹配不上边界，客套删不掉。统一改用 SentenceSplitter.WHITESPACE
    // （= \p{javaWhitespace}，与 Character.isWhitespace 逐字符一致）。
    private static final String BOUNDARY_CLASS =
        "[，。！？：；、,.!?:;" + SentenceSplitter.WHITESPACE + "]";

    // ── LOW 层:独立客套 ───────────────────────────────────────
    //
    // 自谦:必须出现在句首或紧跟分句边界,后面同样要以边界终止,
    // 才视为"独立自谦",避免误伤 "我是一个愚蠢的学生的家长" 这类整句。
    private static final Pattern LOW_SELF_DEPRECATION = Pattern.compile(
        "(^|" + BOUNDARY_CLASS + ")" + SentenceSplitter.WHITESPACE + "*"
        + "(我是一个愚蠢的学生|我是个笨学生|我比较笨|我可能问得比较蠢)"
        + "(?=" + BOUNDARY_CLASS + "|$)"
        + "[，。！？,.!?]?" + SentenceSplitter.WHITESPACE + "*"
    );

    // 独立开场:同上,只有作为"整句开头 + 边界收尾"时才删除。
    private static final Pattern LOW_INDEP_OPENER = Pattern.compile(
        "(^|" + BOUNDARY_CLASS + ")" + SentenceSplitter.WHITESPACE + "*"
        + "(我有一个问题|我想问一下|我想请教一下|请问一下)"
        + "(?=" + BOUNDARY_CLASS + "|$)"
        + "[，。！？,.!?]?" + SentenceSplitter.WHITESPACE + "*"
    );

    // 结尾客套:任意分句边界后 + 常见结尾谢意 + 可选终结符,收尾必须是分句边界或 EOS。
    // 长短语(谢谢啦/谢谢你)排在短短语(谢谢)前,避免被吞成子串。
    private static final Pattern LOW_CLOSING = Pattern.compile(
        "(^|" + BOUNDARY_CLASS + ")" + SentenceSplitter.WHITESPACE + "*"
        + "(谢谢啦|谢谢你|多谢|谢谢|辛苦了|拜托了|麻烦你了|麻烦了)"
        + "[!！。.？?]?"
        + "(?=" + BOUNDARY_CLASS + "|$)"
    );

    // ── MID 层:句首礼貌前缀 ──────────────────────────────────
    //
    // 只在句首或分句开头裁,后面必须紧接实际请求内容(非边界字符);
    // "麻烦(?!你?了)" 用负向前视避免误吃 "麻烦你了 / 麻烦了" 这类结尾客套,
    // 结尾客套应由 LOW_CLOSING 完整删除,不能被 MID 拆成 "你了 / 了"。
    private static final Pattern MID_POLITE_PREFIX = Pattern.compile(
        "(^|" + BOUNDARY_CLASS + ")" + SentenceSplitter.WHITESPACE + "*"
        + "(请|麻烦(?!你?了)|劳驾|帮我)"
        + "(?=[^，。！？：；、,.!?:;\\n" + SentenceSplitter.WHITESPACE + "])"
    );

    // ── HIGH 层:礼貌包裹壳 ──────────────────────────────────
    //
    // 匹配 "你可以X吗 / 可以X吗 / 你知道X吗 / 能不能X吗 / 你能X吗",
    // 中间 X 至少 2 个字符,且不能跨越分句边界;删除时只丢外壳,保留 X 本身。
    // 长壳排在短壳前,避免 "可以" 抢先匹配掉 "你可以" 前缀。
    private static final Pattern HIGH_POLITE_SHELL = Pattern.compile(
        "(^|" + BOUNDARY_CLASS + ")" + SentenceSplitter.WHITESPACE + "*"
        + "(你可以|你知道|你能|能不能|可以)"
        + "([^，。！？：；、,.!?:;\\n]{2,}?)"
        + "吗[?？。！!]?"
    );

    @Override public String getRuleId()      { return "chineseFillerRemoval"; }
    @Override public String getRuleName()    { return "Chinese Filler Removal"; }
    @Override public String getRuleLevel()   { return "Level 1"; }
    @Override public String getDescription() { return "删除中文社交客套(自谦/独立开场/结尾谢意/礼貌前缀/礼貌壳)"; }

    /**
     * 规则主流程:
     *   1) 语言门控 —— 无中文直接 no-op
     *   2) 读 aggressiveness → 映射 LOW/MID/HIGH
     *   3) 通过 ProtectedTextProcessor 只处理未保护片段
     *   4) 每档累积执行,直到无进一步删除
     *   5) 清理因删除产生的残余标点
     */
    @Override
    public StepResult apply(String inputText, RuleConfig config) {
        if (inputText == null) inputText = "";
        int tokensBefore = TokenCounter.count(inputText);
        List<String> changes = new ArrayList<>();

        // 第一步:语言门控。纯英文 prompt 完全不受影响。
        if (!HAS_CHINESE.matcher(inputText).find()) {
            changes.add("未检测到中文,跳过");
            return finalizeStep(inputText, inputText, tokensBefore, changes);
        }

        int aggressiveness = config.getIntParam("aggressiveness", 50);
        String tier = aggressiveness <= 30 ? "LOW" : aggressiveness <= 70 ? "MID" : "HIGH";
        String tierLabel = "[aggressiveness=" + tier + "] ";

        String result = ProtectedTextProcessor.transformOutsideProtectedText(
            inputText,
            segment -> cleanSegment(segment, tier, tierLabel, changes)
        );

        if (changes.isEmpty()) {
            changes.add(tierLabel + "未检测到可删除的中文客套");
        }

        return finalizeStep(inputText, result, tokensBefore, changes);
    }

    /**
     * 逐档累积执行删除,并在末尾做残余标点清理。
     * 与英文 FillerRemovalRule 一致地使用 "progress loop",
     * 让删除产生的新边界能被下一轮匹配继续消化(例如
     * 删掉自谦后,下一句的独立开场就露到 ^,可以继续删)。
     */
    private String cleanSegment(String text, String tier, String tierLabel, List<String> changes) {
        String result = text;

        boolean progress = true;
        while (progress) {
            progress = false;

            // LOW 层(所有档位都执行):独立客套。
            String next = removeBoundaryPhrase(result, LOW_SELF_DEPRECATION, tierLabel, "删除自谦", changes);
            if (!next.equals(result)) { result = next; progress = true; }

            next = removeBoundaryPhrase(result, LOW_INDEP_OPENER, tierLabel, "删除独立开场", changes);
            if (!next.equals(result)) { result = next; progress = true; }

            next = removeBoundaryPhrase(result, LOW_CLOSING, tierLabel, "删除结尾客套", changes);
            if (!next.equals(result)) { result = next; progress = true; }

            // MID 层:句首礼貌前缀。
            if (!tier.equals("LOW")) {
                next = removeBoundaryPhrase(result, MID_POLITE_PREFIX, tierLabel, "删除礼貌前缀", changes);
                if (!next.equals(result)) { result = next; progress = true; }
            }

            // HIGH 层:拆礼貌包裹壳。
            if (tier.equals("HIGH")) {
                next = removeShellKeepMiddle(result, tierLabel, changes);
                if (!next.equals(result)) { result = next; progress = true; }
            }
        }

        // 只清理因本规则删除而产生的残余标点/空白,不做通用标点规范化。
        result = result.replaceAll("^[" + SentenceSplitter.WHITESPACE + "，,]+", "");
        result = result.replaceAll("[" + SentenceSplitter.WHITESPACE + "，,]+$", "");
        result = result.replaceAll("([，,])[，,]+", "$1");

        return result;
    }

    /**
     * 通用"保留边界、删除短语"处理:
     *   pattern 必须是 (^|BOUNDARY)\s*(phrase)... 结构,group1=前置边界(保留),
     *   group2=待删短语。命中的短语若与"绝对不删清单"重叠则原样保留。
     *   同一次调用内联记录 change 日志,避免额外扫一遍原文本。
     */
    private String removeBoundaryPhrase(String text, Pattern pattern, String tierLabel,
                                        String label, List<String> changes) {
        Matcher m = pattern.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String phrase = m.group(2);
            if (overlapsProtected(phrase)) {
                m.appendReplacement(sb, Matcher.quoteReplacement(m.group()));
                continue;
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1)));
            changes.add(tierLabel + label + ": '" + phrase + "'");
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /**
     * HIGH 层:拆礼貌包裹壳。中间 X 必须保留,只删外层壳。
     * 这里独立处理是因为它需要保留 group(3) 中间内容,
     * 不适合套用 removeBoundaryPhrase(那套逻辑只保留 group(1))。
     */
    private String removeShellKeepMiddle(String text, String tierLabel, List<String> changes) {
        Matcher m = HIGH_POLITE_SHELL.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String shellOpen = m.group(2);
            String middle    = m.group(3);
            // 中间 X 直接保留;外壳始终可删,不需要 protected 校验。
            m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1) + middle));
            changes.add(tierLabel + "拆除礼貌壳: '" + shellOpen + middle + "吗' → '" + middle + "'");
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** 判定候选删除文本是否与"绝对不删"清单存在包含关系(任一方向)。 */
    private boolean overlapsProtected(String candidate) {
        if (candidate == null || candidate.isEmpty()) return false;
        for (String p : PROTECTED_SUBSTRINGS) {
            if (candidate.contains(p) || p.contains(candidate)) return true;
        }
        return false;
    }

    /** 组装 StepResult。抽出来避免在门控与主流程两处重复。 */
    private StepResult finalizeStep(String inputText, String outputText,
                                    int tokensBefore, List<String> changes) {
        int tokensAfter = TokenCounter.count(outputText);
        StepResult step = new StepResult();
        step.setRuleName(getRuleName());
        step.setRuleLevel(getRuleLevel());
        step.setInputText(inputText);
        step.setOutputText(outputText);
        step.setTokensBefore(tokensBefore);
        step.setTokensAfter(tokensAfter);
        step.setTokensSaved(tokensBefore - tokensAfter);
        step.setChanges(changes);
        return step;
    }
}
