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
 *   向后兼容保证:新正则与旧正则同构(仅扩充字符类),纯英文输入不含
 *   全角终止符,因此切分结果与旧行为逐字符一致 —— 包括旧正则对连续
 *   终止符(如 "Hi!!" 中第二个 "!")的丢弃行为,本类刻意保持不变。
 *
 *   提供两个入口:
 *     split()        —— 原样切分,保留每句的原始内容(含边界空白)和终止符
 *     splitTrimmed() —— 切分后 trim 并丢弃空白句,对应现有规则消费句子
 *                        列表前的通用预处理
 *
 * 【未来升级方向】
 *   - 连续终止符归并到前一句(如 "真的吗？！" 整体保留),需与各规则的
 *     去重归一化逻辑同步调整,不能在 utility 层单方面改变行为
 *   - 处理英文缩写(e.g. / Dr. / U.S.)和小数点,避免误切
 *   - 支持省略号(…… / ...)与换行作为软分句边界
 *   - 各规则接入本类后,删除其内联的 SENTENCE_PATTERN 常量
 */
public final class SentenceSplitter {

    /**
     * 分句正则:与旧版各规则内联的 "[^.!?]+[.!?]?" 同构,仅把终止符
     * 集合扩展到含全角 。！？；。
     */
    private static final Pattern SENTENCE_PATTERN = Pattern.compile("[^.!?。！？；]+[.!?。！？；]?");

    private SentenceSplitter() {
    }

    /**
     * 原样切分:每个元素保留原始句子内容(含边界空白)和终止符。
     * 空输入返回空列表;纯空白输入返回单元素列表(与旧正则一致)。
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
