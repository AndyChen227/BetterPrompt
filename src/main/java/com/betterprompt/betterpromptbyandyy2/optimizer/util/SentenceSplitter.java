package com.betterprompt.betterpromptbyandyy2.optimizer.util;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 中英双语分句工具 —— 与 ProtectedTextProcessor 同属共享 utility 层,
 * 不是 pipeline 规则,不实现 Rule 接口,供各规则统一调用。
 *
 * 【当前实现】
 *   历史上有 5 条规则各自内联了完全相同的分句正则 "[^.!?]+[.!?]?",
 *   只认 ASCII 终止符,导致整段中文永远被当作一个句子。本类把该正则
 *   收敛为唯一实现,并将终止符集合从 .!? 扩展到含全角 。！？；,
 *   中英混合文本按各自的终止符正确切分。
 *
 *   【守恒不变量】split() 不丢弃任何字符:
 *
 *       String.join("", split(text)).equals(text)
 *
 *   旧正则 "[^.!?]+[.!?]?" 要求每句至少含一个非终止符,落单的终止符
 *   匹配不上就被静默丢弃("Hi!!" 的第二个 "!"、开头的 "？！"、纯标点
 *   串 "..." 整体消失)。该 quirk 在纯英文下几乎无害(连续 "!!" 罕见),
 *   但中文的 "？！" 是常见组合,工具适用范围扩展到中文之后,它就是实打
 *   实的数据丢失 —— 因此契约经论证后主动变更:连续终止符整体归并到前
 *   一句(如 "真的吗？！" 完整保留),开头的落单终止符自成一段。
 *
 *   提供两个入口:
 *     split()        —— 原样切分,保留每句的原始内容(含边界空白)和终止符
 *     splitTrimmed() —— 切分后削去边界空白并丢弃空白句,对应现有规则消费
 *                        句子列表前的通用预处理
 *
 *   【splitTrimmed 契约:只削边界空白,削干净】对任意输入同时成立两条:
 *
 *     (C1) 无残留 —— 返回的每个元素都非空,且首尾字符都不是边界空白
 *     (C2) 只削不改 —— 把 split() 的每个片段按同一空白定义削去首尾空白,
 *          非空结果按顺序恰好等于 splitTrimmed() 的返回;把削掉的空白
 *          原位补回即可逐字符还原原文
 *
 *   这两条合起来堵的是同一类"切分不守恒":C2 防丢失(削掉的必须是空白、
 *   且只能是边界的那一段),C1 防重复。重复是这样发生的:调用方
 *   (各规则的 preserveBoundaryWhitespace)先按 Character.isWhitespace
 *   摘出原文首尾空白、再拼回句子列表前后。若 splitTrimmed 削空白的定义
 *   比调用方窄,那截空白就既留在句首、又被调用方补写一遍。
 *
 *   因此空白定义必须与调用方同源,统一收敛到本类的 isBoundaryWhitespace
 *   (即 Character.isWhitespace)。原实现用 String.trim()(只削 <= U+0020)
 *   ——它不认 U+3000 全角空格,而调用方认,"　今天天气很好。" 于是被写成
 *   "　　今天天气很好。"。注意 NBSP(U+00A0)方向相反:两边都不认它是空白,
 *   它始终留在句子内部、不会被摘出也不会被补写,故一致、不会重复。
 *
 * 【未来升级方向】
 *   - (已完成)连续终止符归并到前一句 —— 由上述守恒不变量落实
 *   - (已完成)splitTrimmed 与边界空白处理统一空白定义
 *   - 各规则的 preserveBoundaryWhitespace 各自内联了一遍
 *     Character.isWhitespace 扫描循环,应改调 isBoundaryWhitespace,
 *     让"什么是边界空白"在代码里也只有一处定义(本轮不动规则文件)
 *   - 处理英文缩写(e.g. / Dr. / U.S.)和小数点,避免误切
 *   - 支持省略号(…… / ...)与换行作为软分句边界
 *   - 各规则接入本类后,删除其内联的 SENTENCE_PATTERN 常量
 */
public final class SentenceSplitter {

    /** 句子终止符集合:ASCII .!? 加全角 。！？；。 */
    private static final String TERMINATORS = ".!?。！？；";

    /**
     * 正则里"空白"的唯一定义 —— 与 isBoundaryWhitespace 同源。
     *
     * <p>Java 正则的 {@code \s} 默认只认 ASCII 的五个空白字符，【不认】全角空格
     * U+3000；而 Character.isWhitespace 认它。两者在纯英文下等价，一旦输入含中文
     * 就分叉：同一段文本，谓词说"这是空白"、正则说"这不是空白"。
     *
     * <p>{@code \p{javaWhitespace}} 直接映射到 Character.isWhitespace，
     * 因此它与 isBoundaryWhitespace 不是"碰巧一致"，而是同一个定义的两种写法。
     * 各规则里语言无关的空白归一化（{@code replaceAll(WHITESPACE + "+", " ")}）
     * 必须走这个常量，不要再内联写 {@code \s}。
     *
     * <p>不适用场景：纯英文短语模板里的 {@code \s+}（如 {@code be\s+concise}）
     * 保持原样 —— 那里两个英文单词之间不可能出现全角空格，换成本常量只是噪音。
     */
    public static final String WHITESPACE = "\\p{javaWhitespace}";

    /**
     * 正则里"句子终止符"的唯一定义 —— 与 isTerminator 同源，直接由 TERMINATORS 拼出。
     *
     * <p>用于"剥掉句尾终止符"这类归一化。旧实现各处内联写死 {@code [.!?]+$}，
     * 只认 ASCII 三个符号，于是中文的「递归是什么？」和「递归是什么」洗出来是
     * 两个不同的键，仅差一个句尾标点的中文重复句去重不了。
     */
    public static final String TERMINATOR_CLASS = "[" + TERMINATORS + "]";

    /**
     * 分句正则,两个分支覆盖字符串中的任意位置,因而切分守恒:
     *   [^T]+[T]*  —— 正文 + 其后紧跟的整串终止符(连续终止符归并到本句)
     *   [T]+       —— 前面没有正文的落单终止符串(如整段开头的 "？！")
     * 任一位置的字符非终止符即匹配前者、是终止符即匹配后者,故相邻匹配
     * 首尾相接、无空隙,join 回去与原文逐字符相同。
     */
    private static final Pattern SENTENCE_PATTERN = Pattern.compile(
            "[^" + TERMINATORS + "]+[" + TERMINATORS + "]*"
                    + "|[" + TERMINATORS + "]+");

    private SentenceSplitter() {
    }

    /**
     * 原样切分:每个元素保留原始句子内容(含边界空白)和终止符,
     * 且满足守恒不变量 join("", split(text)).equals(text)。
     * 空输入返回空列表;纯空白输入返回单元素列表。
     */
    public static List<String> split(String text) {
        if (text == null || text.isEmpty()) {
            return List.of();
        }

        List<String> sentences = new ArrayList<>();
        Matcher matcher = SENTENCE_PATTERN.matcher(text);
        while (matcher.find()) {
            sentences.add(matcher.group());
        }
        return sentences;
    }

    /**
     * 切分并削去每句的边界空白,丢弃空白句 —— 现有规则消费句子列表前的
     * 通用预处理。满足类注释里的 (C1) 无残留 / (C2) 只削不改。
     */
    public static List<String> splitTrimmed(String text) {
        List<String> result = new ArrayList<>();
        for (String sentence : split(text)) {
            String stripped = stripBoundaryWhitespace(sentence);
            if (!stripped.isEmpty()) {
                result.add(stripped);
            }
        }
        return result;
    }

    /**
     * "什么算边界空白"的唯一定义 —— splitTrimmed() 与各规则的
     * preserveBoundaryWhitespace 必须共用它,否则一方摘出、另一方保留的
     * 那截空白会被写出两份(见类注释)。
     *
     * 采用 Character.isWhitespace:它认全角空格 U+3000、不认 NBSP
     * U+00A0,与调用方现有的边界扫描逐字符一致。
     */
    public static boolean isBoundaryWhitespace(char c) {
        return Character.isWhitespace(c);
    }

    /**
     * "什么算句子终止符"的唯一定义 —— 与 isBoundaryWhitespace 对称:
     * SENTENCE_PATTERN 与各规则里"这句话是否已经收尾"的判断必须共用它,
     * 否则同一份文本会在"能不能在此切句"和"要不要按已收尾来处理"两处
     * 得到互相矛盾的答案。
     *
     * SentenceBudgetRule 的省略号拼接就是这样分叉的:它按本类切句(认全角),
     * 却用手写的 endsWith(".")/("?")/("!") 判断收尾(只认 ASCII),于是
     * 中文截断拼成「第三句。...」、英文拼成「Third. ...」,同一条规则在
     * 两种语言下输出形态不一致。
     */
    public static boolean isTerminator(char c) {
        return TERMINATORS.indexOf(c) >= 0;
    }

    /**
     * 按 isBoundaryWhitespace 削去首尾空白。行为等同 String.strip(),
     * 但刻意走本类的谓词而非依赖 JDK 的巧合一致,让空白定义只有一处。
     */
    private static String stripBoundaryWhitespace(String sentence) {
        int start = 0;
        int end = sentence.length();
        while (start < end && isBoundaryWhitespace(sentence.charAt(start))) {
            start++;
        }
        while (end > start && isBoundaryWhitespace(sentence.charAt(end - 1))) {
            end--;
        }
        return sentence.substring(start, end);
    }

}
