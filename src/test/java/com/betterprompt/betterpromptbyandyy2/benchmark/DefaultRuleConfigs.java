package com.betterprompt.betterpromptbyandyy2.benchmark;

import com.betterprompt.betterpromptbyandyy2.model.RuleConfig;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 前端默认规则配置的服务端镜像。
 *
 * 严格对应 src/main/resources/static/app.js 中的 state.rules:
 *  - 16 条规则:10 条 Level 1 + 6 条 Level 2
 *  - 14 条默认启用,2 条默认禁用(sentenceBudget、lengthControl)
 *  - 参数值与前端 state.rules 一致(如 fillerRemoval.aggressiveness = 50、
 *    chineseFillerRemoval.aggressiveness = 50)
 *
 * Harness 用它构造和前端「一键 optimize」等价的请求,保证评测口径与生产一致。
 * 若前端默认值调整,这里也要同步。
 */
final class DefaultRuleConfigs {

    private DefaultRuleConfigs() {}

    /**
     * 返回一份全新的、和前端默认完全一致的规则配置。
     *
     * 使用 LinkedHashMap 保留插入顺序,便于人读日志/报告时按流水线执行顺序观察。
     *
     * @return ruleId → RuleConfig 的有序映射
     */
    static Map<String, RuleConfig> frontendDefaults() {
        Map<String, RuleConfig> map = new LinkedHashMap<>();

        // ── Level 1 ────────────────────────────────────────────────
        map.put("fillerRemoval",              build(true,  Map.of("aggressiveness", 50)));
        map.put("chineseFillerRemoval",       build(true,  Map.of("aggressiveness", 50)));
        map.put("caseNormalizer",             build(true,  Map.of("uppercaseRatioThreshold", 0.9, "minLetters", 8)));
        map.put("taskAnalyzer",               build(true,  Map.of()));
        map.put("semanticCompressor",         build(true,  Map.of("compressionLevel", 50)));
        map.put("structureMinimizer",         build(true,  Map.of()));
        map.put("duplicateSentenceRemover",   build(true,  Map.of("caseInsensitive", true, "keepFirst", true)));
        map.put("duplicatePhraseReducer",     build(true,  Map.of("maxPhraseLength", 3, "caseInsensitive", true)));
        map.put("punctuationNormalizer",      build(true,  Map.of()));
        map.put("numberNormalizer",           build(true,  Map.of()));

        // ── Level 2 ────────────────────────────────────────────────
        map.put("outputFormatDeduplicator",   build(true,  Map.of()));
        map.put("constraintDeduplicator",     build(true,  Map.of()));
        map.put("instructionConflictDetector",build(true,  Map.of()));
        map.put("sentenceBudget",             build(false, Map.of("maxSentences", 3)));
        map.put("lengthControl",              build(false, Map.of("maxWords", 50)));
        map.put("formatControl",              build(true,  Map.of()));

        return map;
    }

    /**
     * 构造单条 RuleConfig。
     *
     * @param enabled 是否启用
     * @param params  规则参数(不可空,可为 Map.of())
     * @return 填充完毕的 RuleConfig 实例
     */
    private static RuleConfig build(boolean enabled, Map<String, Object> params) {
        RuleConfig cfg = new RuleConfig();
        cfg.setEnabled(enabled);
        // 复制成 LinkedHashMap,避免使用 Map.of 的不可变实例带来的下游意外
        cfg.setParams(new LinkedHashMap<>(params));
        return cfg;
    }
}
