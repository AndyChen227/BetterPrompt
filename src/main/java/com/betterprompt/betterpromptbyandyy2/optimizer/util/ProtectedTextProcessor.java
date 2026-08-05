package com.betterprompt.betterpromptbyandyy2.optimizer.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Applies text transformations only outside protected text spans.
 */
public final class ProtectedTextProcessor {

    private static final Pattern MARKDOWN_CODE_PATTERN = Pattern.compile(
            "```[\\s\\S]*?```|`[^`\\r\\n]*`"
    );

    /**
     * A 类引号对（无歧义配对）：键为开符号、值为闭符号，两者本身就是不同字符。
     *
     * <p>这一类【完全跳过边界检查】—— 「」的 」 只可能是闭符号，不可能是别的东西，
     * 不需要靠上下文猜它是开还是闭。B 类（ASCII 的 " 和 '）开闭同形，才必须靠
     * 前后字符猜，边界启发式是为它们准备的。
     *
     * <p>旧实现把 “” 也套进了 B 类的 ASCII 边界白名单，导致
     * 「请保留“原文”，其余压缩」里的 ” 因为后面跟着全角逗号被判为无效闭引号，
     * 整段保护失效 —— 中文不用空格分词，引号天然贴着汉字和全角标点，
     * 这套建立在英文排版习惯上的启发式在中文里几乎永远不成立。
     *
     * <p>注意 ‘’（U+2018/U+2019）【不属于】A 类：’ 在英文中兼任撇号（don't / isn't），
     * 若取消检查，"I said ‘it isn't so’" 会在 isn' 处提前闭合，破坏现有英文行为。
     */
    private static final Map<Character, Character> UNAMBIGUOUS_QUOTE_PAIRS = Map.of(
            '\u300c', '\u300d',   // 「」直角引号
            '\u300e', '\u300f',   // 『』白色直角引号
            '\u300a', '\u300b',   // 《》书名号
            '\u201c', '\u201d'    // “”弯引号
    );

    private ProtectedTextProcessor() {
    }

    public static String transformOutsideProtectedText(String text, UnaryOperator<String> transformer) {
        if (text == null || text.isEmpty() || transformer == null) {
            return text;
        }

        StringBuilder result = new StringBuilder(text.length());
        List<Segment> segments = splitIntoSegments(text);
        for (int i = 0; i < segments.size(); i++) {
            Segment segment = segments.get(i);
            if (segment.isProtectedSegment()) {
                result.append(segment.getText());
            } else {
                String transformed = transformer.apply(segment.getText());
                result.append(restoreBoundaryWhitespace(segment.getText(), transformed, segments, i));
            }
        }
        return result.toString();
    }

    public static String transformOutsideMarkdownCode(String text, UnaryOperator<String> transformer) {
        return transformOutsideProtectedText(text, transformer);
    }

    public static List<Segment> splitIntoSegments(String input) {
        if (input == null || input.isEmpty()) {
            return List.of(new Segment(input == null ? "" : input, false));
        }

        List<Segment> segments = new ArrayList<>();
        List<Range> protectedRanges = findProtectedRanges(input);
        int cursor = 0;

        for (Range range : protectedRanges) {
            if (cursor < range.start()) {
                segments.add(new Segment(input.substring(cursor, range.start()), false));
            }
            segments.add(new Segment(input.substring(range.start(), range.end()), true));
            cursor = range.end();
        }

        if (cursor < input.length()) {
            segments.add(new Segment(input.substring(cursor), false));
        }
        if (segments.isEmpty()) {
            return List.of(new Segment(input, false));
        }
        return segments;
    }

    private static String restoreBoundaryWhitespace(
            String original,
            String transformed,
            List<Segment> segments,
            int segmentIndex
    ) {
        if (transformed == null || transformed.isEmpty()) {
            return transformed;
        }

        String result = transformed;
        if (segmentIndex > 0
                && segments.get(segmentIndex - 1).isProtectedSegment()
                && startsWithWhitespace(original)
                && !startsWithWhitespace(result)) {
            result = boundaryWhitespacePrefix(original) + result;
        }
        if (segmentIndex + 1 < segments.size()
                && segments.get(segmentIndex + 1).isProtectedSegment()
                && endsWithWhitespace(original)
                && !endsWithWhitespace(result)) {
            result = result + boundaryWhitespaceSuffix(original);
        }
        return result;
    }

    private static boolean startsWithWhitespace(String text) {
        return text != null && !text.isEmpty() && Character.isWhitespace(text.charAt(0));
    }

    private static boolean endsWithWhitespace(String text) {
        return text != null && !text.isEmpty() && Character.isWhitespace(text.charAt(text.length() - 1));
    }

    private static String boundaryWhitespacePrefix(String text) {
        int index = 0;
        while (index < text.length() && Character.isWhitespace(text.charAt(index))) {
            if (text.charAt(index) == '\r' || text.charAt(index) == '\n') {
                return leadingWhitespace(text);
            }
            index++;
        }
        return " ";
    }

    private static String boundaryWhitespaceSuffix(String text) {
        int index = text.length() - 1;
        while (index >= 0 && Character.isWhitespace(text.charAt(index))) {
            if (text.charAt(index) == '\r' || text.charAt(index) == '\n') {
                return trailingWhitespace(text);
            }
            index--;
        }
        return " ";
    }

    private static String leadingWhitespace(String text) {
        int index = 0;
        while (index < text.length() && Character.isWhitespace(text.charAt(index))) {
            index++;
        }
        return text.substring(0, index);
    }

    private static String trailingWhitespace(String text) {
        int index = text.length();
        while (index > 0 && Character.isWhitespace(text.charAt(index - 1))) {
            index--;
        }
        return text.substring(index);
    }

    private static List<Range> findProtectedRanges(String input) {
        List<Range> ranges = new ArrayList<>();
        Matcher matcher = MARKDOWN_CODE_PATTERN.matcher(input);
        while (matcher.find()) {
            ranges.add(new Range(matcher.start(), matcher.end()));
        }

        ranges.addAll(findQuotedTextRanges(input, ranges));
        return mergeRanges(ranges);
    }

    private static List<Range> findQuotedTextRanges(String input, List<Range> codeRanges) {
        List<Range> quotedRanges = new ArrayList<>();
        int codeIndex = 0;
        QuoteState quote = null;

        for (int i = 0; i < input.length(); i++) {
            if (codeIndex < codeRanges.size() && i >= codeRanges.get(codeIndex).end()) {
                codeIndex++;
            }
            if (codeIndex < codeRanges.size() && i == codeRanges.get(codeIndex).start()) {
                i = codeRanges.get(codeIndex).end() - 1;
                continue;
            }

            char current = input.charAt(i);
            if (quote == null) {
                Character close = closingQuoteForOpening(input, i, current);
                if (close != null) {
                    quote = new QuoteState(i, current, close, UNAMBIGUOUS_QUOTE_PAIRS.containsKey(current));
                }
                continue;
            }

            // A 类就近配对：正在找闭符号时又遇到同一个开符号，说明前一个开符号是孤儿
            // （用户漏打了闭符号）。把起点重置到新位置，让保护区取最近的一对。
            // 否则「开头「，中间，末尾「原文」」里第一个孤儿「会和结尾的」配上，
            // 整段被当作受保护区 —— 一个漏打的符号就让后文全部免疫规则，
            // 属于静默失效，方向危险。就近配对使孤儿开符号被后来者顶掉。
            if (quote.unambiguous() && current == quote.openQuote()) {
                quote = new QuoteState(i, current, quote.closeQuote(), true);
                continue;
            }

            if (current == quote.closeQuote() && isClosingHere(input, i, current, quote)) {
                quotedRanges.add(new Range(quote.start(), i + 1));
                quote = null;
            }
        }

        return quotedRanges;
    }

    private static Character closingQuoteForOpening(String input, int index, char current) {
        if (isEscaped(input, index)) {
            return null;
        }
        // A 类：查表即可，开符号无歧义，不做边界检查
        Character unambiguousClose = UNAMBIGUOUS_QUOTE_PAIRS.get(current);
        if (unambiguousClose != null) {
            return unambiguousClose;
        }
        // B 类：开闭同形，必须靠前后字符判断当前这个到底是开还是闭
        if (current == '"') {
            return isValidOpeningQuote(input, index) ? '"' : null;
        }
        if (current == '\'') {
            return isValidOpeningQuote(input, index) && !isApostrophe(input, index) ? '\'' : null;
        }
        if (current == '\u2018') {
            return '\u2019';
        }
        return null;
    }

    /**
     * 当前位置是否构成合法闭合点。A 类无歧义，遇到对应闭符号即闭合；
     * B 类仍走原有的边界启发式与转义判断。
     */
    private static boolean isClosingHere(String input, int index, char current, QuoteState quote) {
        if (quote.unambiguous()) {
            return true;
        }
        return isValidClosingQuote(input, index, current) && !isEscaped(input, index);
    }

    private static boolean isValidOpeningQuote(String input, int index) {
        return hasNonWhitespaceAfter(input, index)
                && (index == 0 || Character.isWhitespace(input.charAt(index - 1))
                || isOpeningBoundary(input.charAt(index - 1)));
    }

    private static boolean isValidClosingQuote(String input, int index, char current) {
        if (current == '\'' && isApostrophe(input, index)) {
            return false;
        }
        return index > 0
                && !Character.isWhitespace(input.charAt(index - 1))
                && (index == input.length() - 1 || Character.isWhitespace(input.charAt(index + 1))
                || isClosingBoundary(input.charAt(index + 1)));
    }

    private static boolean hasNonWhitespaceAfter(String input, int index) {
        return index + 1 < input.length() && !Character.isWhitespace(input.charAt(index + 1));
    }

    private static boolean isOpeningBoundary(char c) {
        return c == '(' || c == '[' || c == '{' || c == '<'
                || c == ':' || c == '=' || c == '-' || c == ','
                || isCjkContext(c);
    }

    private static boolean isClosingBoundary(char c) {
        return c == '.' || c == ',' || c == '!' || c == '?' || c == ':' || c == ';'
                || c == ')' || c == ']' || c == '}' || c == '>'
                || isCjkContext(c);
    }

    /**
     * B 类引号的边界白名单为什么要加这一段：原白名单只有 ASCII 标点，
     * 隐含假设是"引号旁边不是空白就是英文标点"—— 这是英文排版习惯。
     * 中文不用空格分词，"请保留"原文"这句"里的引号前后直接就是汉字，
     * 于是 ASCII 白名单一条都不命中，B 类引号在中文里等于不工作。
     *
     * <p>覆盖三段：CJK 汉字、CJK 标点（含全角空格 U+3000、。、《》等）、
     * 全角 ASCII 变体（，！？：；（）等）。
     */
    private static boolean isCjkContext(char c) {
        return (c >= '\u4e00' && c <= '\u9fff')
                || (c >= '\u3000' && c <= '\u303f')
                || (c >= '\uff00' && c <= '\uffef');
    }

    private static boolean isApostrophe(String input, int index) {
        return index > 0
                && index + 1 < input.length()
                && Character.isLetterOrDigit(input.charAt(index - 1))
                && Character.isLetterOrDigit(input.charAt(index + 1));
    }

    private static boolean isEscaped(String input, int index) {
        int slashCount = 0;
        for (int i = index - 1; i >= 0 && input.charAt(i) == '\\'; i--) {
            slashCount++;
        }
        return slashCount % 2 == 1;
    }

    private static List<Range> mergeRanges(List<Range> ranges) {
        if (ranges.isEmpty()) {
            return List.of();
        }

        ranges.sort((left, right) -> Integer.compare(left.start(), right.start()));
        List<Range> merged = new ArrayList<>();
        Range current = ranges.get(0);
        for (int i = 1; i < ranges.size(); i++) {
            Range next = ranges.get(i);
            if (next.start() <= current.end()) {
                current = new Range(current.start(), Math.max(current.end(), next.end()));
            } else {
                merged.add(current);
                current = next;
            }
        }
        merged.add(current);
        return merged;
    }

    private record Range(int start, int end) {
    }

    private record QuoteState(int start, char openQuote, char closeQuote, boolean unambiguous) {
    }

    public static final class Segment {
        private final String text;
        private final boolean protectedSegment;

        public Segment(String text, boolean protectedSegment) {
            this.text = text;
            this.protectedSegment = protectedSegment;
        }

        public String getText() {
            return text;
        }

        public boolean isProtectedSegment() {
            return protectedSegment;
        }
    }

}
