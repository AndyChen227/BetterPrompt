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
 *     splitTrimmed() —— 切分后 trim 并丢弃空白句,对应现有规则消费句子
 *                        列表前的通用预处理
 *
 * 【未来升级方向】
 *   - (已完成)连续终止符归并到前一句 —— 由上述守恒不变量落实
 *   - splitTrimmed() 用的是 String.trim()(只削 <= U+0020),与调用方
 *     按 Character.isWhitespace 判定边界空白的逻辑不一致:U+3000 全角
 *     空格能被调用方识别为边界、却留在句首,会被重复写出一份。改用
 *     String.strip() 可对齐,但那是 splitTrimmed() 的另一次契约变更,
 *     需与各规则的边界空白处理一并评估
 *   - 处理英文缩写(e.g. / Dr. / U.S.)和小数点,避免误切
 *   - 支持省略号(…… / ...)与换行作为软分句边界
 *   - 各规则接入本类后,删除其内联的 SENTENCE_PATTERN 常量
 */
public final class SentenceSplitter {

    /** 句子终止符集合:ASCII .!? 加全角 。！？；。 */
    private static final String TERMINATORS = ".!?。！？；";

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
     * 切分并 trim,丢弃空白句 —— 现有规则消费句子列表前的通用预处理。
     */
    public static List<String> splitTrimmed(String text) {
        List<String> result = new ArrayList<>();
        for (String sentence : split(text)) {
            String trimmed = sentence.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }

}
