package com.betterprompt.betterpromptbyandyy2.benchmark;

import com.betterprompt.betterpromptbyandyy2.model.OptimizationRequest;
import com.betterprompt.betterpromptbyandyy2.model.OptimizationResult;
import com.betterprompt.betterpromptbyandyy2.optimizer.RuleEngine;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * BetterPrompt 离线评测 Harness。
 *
 * 设计目标:把 RuleEngine 当作黑盒,对固定数据集批量跑一次「等价前端一键 optimize」,
 * 产出可复现的 token 压缩成绩单。用于回归/版本对比,不参与业务链路。
 *
 * 工作流程:
 *   1. 从 benchmark/dataset/prompts.json 读取样本(每条 {id, source, prompt})
 *   2. 用 {@link DefaultRuleConfigs} 复刻前端默认规则配置(15 条,13 启用)
 *   3. 依次调用注入的真实 RuleEngine bean 完成 optimize
 *   4. 收集 per-prompt 指标(original / final / saved / rate)+ 按规则 tokensSaved
 *   5. 聚合整体指标(样本数、平均/中位/最小/最大压缩率、总节省)与按规则贡献
 *   6. 写出 benchmark/results/benchmark-results.json 与 benchmark-report.md
 *
 * 执行方式(默认不随 mvn test 运行):
 *   mvn test -Dgroups=benchmark -Dbenchmark=true
 *
 * 说明:@Tag("benchmark") 满足按 tag 过滤;@EnabledIfSystemProperty 保证在未显式打开
 * 系统属性时 JUnit 跳过该测试,避免因 pom 未配置 excludedGroups 而误跑。
 */
@SpringBootTest
@Tag("benchmark")
@EnabledIfSystemProperty(named = "benchmark", matches = "true")
class BenchmarkHarness {

    /** 数据集路径(相对项目根)。 */
    private static final Path DATASET_PATH = Paths.get("benchmark", "dataset", "prompts.json");

    /** 结果输出目录(相对项目根)。 */
    private static final Path RESULTS_DIR = Paths.get("benchmark", "results");

    /** 机器可读结果。 */
    private static final Path RESULTS_JSON = RESULTS_DIR.resolve("benchmark-results.json");

    /** 人读报告。 */
    private static final Path REPORT_MD = RESULTS_DIR.resolve("benchmark-report.md");

    /** 通过 Spring 装配注入的真实 RuleEngine bean,和线上 controller 用的是同一份。 */
    @Autowired
    private RuleEngine ruleEngine;

    /** Spring Boot 已配好的 Jackson ObjectMapper,支持 record 反序列化。 */
    @Autowired
    private ObjectMapper objectMapper;

    /**
     * Harness 主入口。见类级注释里的 6 步流程。
     *
     * 只在 -Dbenchmark=true 时执行,避免拖慢常规单测。
     */
    @Test
    void runBenchmark() throws Exception {
        List<PromptSample> samples = loadDataset();
        if (samples.isEmpty()) {
            throw new IllegalStateException("Dataset is empty: " + DATASET_PATH.toAbsolutePath());
        }

        List<PerPromptResult> perPrompt = new ArrayList<>();
        for (PromptSample sample : samples) {
            perPrompt.add(evaluate(sample));
        }

        // 按语言分组聚合(real-zh → zh、stress-en → en);全量合计单独放 totalOverall。
        List<GroupResult> groups = aggregateGroups(perPrompt);
        OverallStats totalOverall = aggregateOverall(perPrompt);

        Files.createDirectories(RESULTS_DIR);
        writeJsonReport(groups, totalOverall);
        writeMarkdownReport(groups, totalOverall);

        System.out.println("[Benchmark] Evaluated " + samples.size() + " samples across "
                + groups.size() + " group(s).");
        System.out.println("[Benchmark] JSON:     " + RESULTS_JSON.toAbsolutePath());
        System.out.println("[Benchmark] Markdown: " + REPORT_MD.toAbsolutePath());
    }

    // ─────────────────────────────────────────────────────────────
    //  分组:按 source 的语言后缀把样本聚成若干组
    // ─────────────────────────────────────────────────────────────

    /**
     * 把 per-prompt 结果按语言分组,并在每组内部复用整体聚合逻辑。
     *
     * 分组键取 source 的语言后缀(最后一个 '-' 之后的片段):
     * {@code real-zh → zh}、{@code stress-en → en}、将来 {@code real-en → en}。
     * 这样"真实英文"和"合成英文"会自然并入同一个 en 组。
     * 组的先后顺序按其在数据集中的首次出现顺序(zh 在前、en 在后)。
     *
     * @param perPrompt 全部样本的评测结果(保持数据集原始顺序)
     * @return 分组结果列表,每组含 overall / byRule / perPrompt,结构与非分组时一致
     */
    private List<GroupResult> aggregateGroups(List<PerPromptResult> perPrompt) {
        // LinkedHashMap 保留首次出现顺序,保证 zh 组排在 en 组前面
        Map<String, List<PerPromptResult>> buckets = new LinkedHashMap<>();
        for (PerPromptResult r : perPrompt) {
            buckets.computeIfAbsent(groupIdFor(r.source()), k -> new ArrayList<>()).add(r);
        }

        List<GroupResult> groups = new ArrayList<>();
        for (Map.Entry<String, List<PerPromptResult>> e : buckets.entrySet()) {
            String groupId = e.getKey();
            List<PerPromptResult> sub = e.getValue();
            groups.add(new GroupResult(
                    groupId,
                    labelFor(groupId),
                    sub.size(),
                    aggregateOverall(sub),
                    aggregateByRule(sub),
                    sub
            ));
        }
        return groups;
    }

    /**
     * 从 source 提取分组键(语言后缀)。
     *
     * @param source 样本来源标签,如 {@code real-zh} / {@code stress-en}
     * @return 语言组 id,如 {@code zh} / {@code en};无法解析时回退为 {@code other}
     */
    private static String groupIdFor(String source) {
        if (source == null || source.isBlank()) return "other";
        int dash = source.lastIndexOf('-');
        String lang = dash >= 0 ? source.substring(dash + 1) : source;
        return lang.isBlank() ? "other" : lang.toLowerCase(Locale.ROOT);
    }

    /**
     * 分组键 → 人读标签。前端 Page 5 也会用到该 label 作为板块标题。
     *
     * @param groupId 语言组 id
     * @return 该组的中文标签
     */
    private static String labelFor(String groupId) {
        return switch (groupId) {
            case "zh" -> "中文真实 Prompt (real-zh)";
            case "en" -> "英文合成压力样本 (stress-en)";
            default -> groupId;
        };
    }

    // ─────────────────────────────────────────────────────────────
    //  Step 1 —— 读取数据集
    // ─────────────────────────────────────────────────────────────

    /**
     * 从磁盘读取 prompts.json,反序列化为样本列表。
     *
     * @return 样本列表(顺序保持文件中的原始顺序)
     * @throws Exception JSON 解析或 IO 异常
     */
    private List<PromptSample> loadDataset() throws Exception {
        byte[] bytes = Files.readAllBytes(DATASET_PATH);
        return objectMapper.readValue(bytes, new TypeReference<List<PromptSample>>() {});
    }

    // ─────────────────────────────────────────────────────────────
    //  Step 2-3 —— 单条 prompt 评测
    // ─────────────────────────────────────────────────────────────

    /**
     * 用前端默认配置对单条样本跑 optimize,并提取本次评测所需的指标。
     *
     * 注意:{@code OptimizationResult.TokenStats.byRule} 的 key 是规则显示名
     * (rule.getRuleName(),例如 "Filler Removal"),不是 ruleId。此处保持原样透传,
     * 后续聚合也统一按规则显示名。
     *
     * @param sample 单条样本
     * @return 该样本的 per-prompt 指标
     */
    private PerPromptResult evaluate(PromptSample sample) {
        OptimizationRequest req = new OptimizationRequest();
        req.setPrompt(sample.prompt());
        req.setRules(DefaultRuleConfigs.frontendDefaults());

        OptimizationResult res = ruleEngine.optimize(req);
        OptimizationResult.TokenStats stats = res.getTokenStats();

        int originalTokens = stats.getOriginal();
        int finalTokens = stats.getFinalTokens();
        int tokensSaved = Math.max(0, originalTokens - finalTokens);
        double compressionRate = stats.getCompressionRate();

        Map<String, Integer> byRuleCopy = stats.getByRule() != null
                ? new LinkedHashMap<>(stats.getByRule())
                : new LinkedHashMap<>();

        return new PerPromptResult(
                sample.id(),
                sample.source(),
                originalTokens,
                finalTokens,
                tokensSaved,
                compressionRate,
                byRuleCopy
        );
    }

    // ─────────────────────────────────────────────────────────────
    //  Step 4 —— 聚合
    // ─────────────────────────────────────────────────────────────

    /**
     * 聚合整体指标:样本数、总节省、平均/中位/最小/最大压缩率、每条平均节省。
     *
     * 中位数按压缩率排序后取中间值(偶数样本数时取两个中间值均值)。
     *
     * @param perPrompt 每条样本的评测结果
     * @return 整体聚合指标
     */
    private OverallStats aggregateOverall(List<PerPromptResult> perPrompt) {
        int n = perPrompt.size();
        long totalOriginal = 0L;
        long totalFinal = 0L;
        long totalSaved = 0L;
        double[] rates = new double[n];
        double sumRate = 0.0;
        double minRate = Double.POSITIVE_INFINITY;
        double maxRate = Double.NEGATIVE_INFINITY;

        for (int i = 0; i < n; i++) {
            PerPromptResult r = perPrompt.get(i);
            totalOriginal += r.originalTokens();
            totalFinal    += r.finalTokens();
            totalSaved    += r.tokensSaved();
            double rate = r.compressionRate();
            rates[i] = rate;
            sumRate += rate;
            if (rate < minRate) minRate = rate;
            if (rate > maxRate) maxRate = rate;
        }

        Arrays.sort(rates);
        double median;
        if (n == 0) {
            median = 0.0;
        } else if (n % 2 == 1) {
            median = rates[n / 2];
        } else {
            median = (rates[n / 2 - 1] + rates[n / 2]) / 2.0;
        }

        double avgRate = n > 0 ? sumRate / n : 0.0;
        double avgSavedPerPrompt = n > 0 ? (double) totalSaved / n : 0.0;

        return new OverallStats(
                n,
                totalOriginal,
                totalFinal,
                totalSaved,
                round1(avgRate),
                round1(median),
                n > 0 ? round1(minRate) : 0.0,
                n > 0 ? round1(maxRate) : 0.0,
                round2(avgSavedPerPrompt)
        );
    }

    /**
     * 按规则聚合贡献指标。
     *
     * 对每条规则统计:
     *  - totalTokensSaved:跨数据集总节省
     *  - triggeredCount:该规则 tokensSaved &gt; 0 的样本数
     *  - avgTokensSavedWhenTriggered:触发时的平均节省(仅在触发样本上平均)
     *
     * 返回结果按 totalTokensSaved 降序排列,便于报告直接展示「贡献榜」。
     *
     * @param perPrompt 每条样本的评测结果
     * @return 按贡献降序排列的规则贡献列表
     */
    private List<RuleContribution> aggregateByRule(List<PerPromptResult> perPrompt) {
        // 用有序 Map 汇总,保留首次出现顺序(即规则执行顺序)
        Map<String, long[]> agg = new LinkedHashMap<>(); // ruleName -> [totalSaved, triggeredCount]
        for (PerPromptResult r : perPrompt) {
            for (Map.Entry<String, Integer> e : r.byRule().entrySet()) {
                String ruleName = e.getKey();
                int saved = e.getValue() != null ? e.getValue() : 0;
                long[] slot = agg.computeIfAbsent(ruleName, k -> new long[2]);
                slot[0] += saved;
                if (saved > 0) slot[1] += 1;
            }
        }

        List<RuleContribution> list = new ArrayList<>();
        for (Map.Entry<String, long[]> e : agg.entrySet()) {
            long total = e.getValue()[0];
            long triggered = e.getValue()[1];
            double avgWhenTriggered = triggered > 0 ? (double) total / triggered : 0.0;
            list.add(new RuleContribution(
                    e.getKey(),
                    total,
                    triggered,
                    round2(avgWhenTriggered)
            ));
        }
        list.sort(Comparator.comparingLong(RuleContribution::totalTokensSaved).reversed());
        return list;
    }

    // ─────────────────────────────────────────────────────────────
    //  Step 5 —— 报告输出
    // ─────────────────────────────────────────────────────────────

    /**
     * 输出机器可读的 JSON 成绩单,供前端后续消费。
     *
     * 分组结构(每组内部字段与旧的非分组结构完全一致):
     *   {
     *     "generatedAt": ISO-8601,
     *     "groups": [
     *       {
     *         "groupId": "zh",
     *         "label": "...",
     *         "sampleCount": N,
     *         "overall":  { ... },
     *         "byRule":   [ { ruleName, totalTokensSaved, triggeredCount, avgTokensSavedWhenTriggered } ],
     *         "perPrompt":[ { id, source, originalTokens, finalTokens, tokensSaved, compressionRate, byRule } ]
     *       },
     *       { "groupId": "en", ... }
     *     ],
     *     "totalOverall": { ... }   // 全量合计,单独放,不与分组混淆
     *   }
     */
    private void writeJsonReport(List<GroupResult> groups,
                                 OverallStats totalOverall) throws Exception {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("generatedAt", OffsetDateTime.now().toString());
        root.put("groups", groups);
        root.put("totalOverall", totalOverall);

        ObjectMapper pretty = objectMapper.copy().enable(SerializationFeature.INDENT_OUTPUT);
        Files.writeString(RESULTS_JSON, pretty.writeValueAsString(root));
    }

    /**
     * 输出人读 Markdown 报告:按分组各出一节(整体总表 + 规则贡献榜),末尾附全量合计。
     *
     * 只放关键表,不放原文对比;需要细节看 JSON。
     */
    private void writeMarkdownReport(List<GroupResult> groups,
                                     OverallStats totalOverall) throws Exception {
        int totalSamples = 0;
        for (GroupResult g : groups) totalSamples += g.sampleCount();

        StringBuilder sb = new StringBuilder();
        sb.append("# BetterPrompt Benchmark Report\n\n");
        sb.append("- Generated: ").append(OffsetDateTime.now()).append('\n');
        sb.append("- Groups: ").append(groups.size()).append('\n');
        sb.append("- Total sample count: ").append(totalSamples).append('\n');
        sb.append('\n');

        // 每个分组一节
        for (GroupResult g : groups) {
            sb.append("## Group: ").append(g.label())
              .append(" (`").append(g.groupId()).append("`)\n\n");
            sb.append("- Sample count: ").append(g.sampleCount()).append('\n');
            sb.append('\n');
            appendOverallTable(sb, g.overall());
            appendByRuleTable(sb, g.byRule(), g.sampleCount());
        }

        // 全量合计(单独一节,不与分组混淆)
        sb.append("## Total (all groups)\n\n");
        appendOverallTable(sb, totalOverall);

        Files.writeString(REPORT_MD, sb.toString());
    }

    /** 追加一张整体指标总表。 */
    private void appendOverallTable(StringBuilder sb, OverallStats overall) {
        sb.append("### Overall\n\n");
        sb.append("| Metric | Value |\n");
        sb.append("| --- | ---: |\n");
        sb.append("| Total original tokens | ").append(overall.totalOriginalTokens()).append(" |\n");
        sb.append("| Total final tokens | ").append(overall.totalFinalTokens()).append(" |\n");
        sb.append("| Total tokens saved | ").append(overall.totalTokensSaved()).append(" |\n");
        sb.append("| Avg tokens saved per prompt | ").append(overall.avgTokensSavedPerPrompt()).append(" |\n");
        sb.append("| Avg compression rate (%) | ").append(overall.avgCompressionRate()).append(" |\n");
        sb.append("| Median compression rate (%) | ").append(overall.medianCompressionRate()).append(" |\n");
        sb.append("| Min compression rate (%) | ").append(overall.minCompressionRate()).append(" |\n");
        sb.append("| Max compression rate (%) | ").append(overall.maxCompressionRate()).append(" |\n");
        sb.append('\n');
    }

    /** 追加一张按贡献降序排列的规则表。 */
    private void appendByRuleTable(StringBuilder sb, List<RuleContribution> byRule, int sampleCount) {
        sb.append("### Per-Rule Contribution\n\n");
        sb.append("Rules sorted by total tokens saved across this group.\n\n");
        sb.append("| Rank | Rule | Total Saved | Triggered on | Avg when triggered |\n");
        sb.append("| ---: | --- | ---: | ---: | ---: |\n");
        int rank = 1;
        for (RuleContribution rc : byRule) {
            sb.append("| ").append(rank++).append(" | ")
              .append(rc.ruleName()).append(" | ")
              .append(rc.totalTokensSaved()).append(" | ")
              .append(rc.triggeredCount()).append(" / ").append(sampleCount).append(" | ")
              .append(rc.avgTokensSavedWhenTriggered()).append(" |\n");
        }
        sb.append('\n');
    }

    // ─────────────────────────────────────────────────────────────
    //  数值工具
    // ─────────────────────────────────────────────────────────────

    /** 保留 1 位小数(用于百分比压缩率)。 */
    private static double round1(double v) { return Math.round(v * 10.0) / 10.0; }

    /** 保留 2 位小数(用于平均节省这类小额指标)。 */
    private static double round2(double v) { return Math.round(v * 100.0) / 100.0; }

    // ─────────────────────────────────────────────────────────────
    //  数据结构(record)
    // ─────────────────────────────────────────────────────────────

    /**
     * 数据集单条样本。字段与 prompts.json 中的对象一一对应。
     */
    record PromptSample(String id, String source, String prompt) {}

    /**
     * 单条 prompt 的评测结果。
     *
     * @param id              样本 ID
     * @param source          样本来源标签
     * @param originalTokens  原始 token 数
     * @param finalTokens     最终 token 数
     * @param tokensSaved     节省 token 数(originalTokens - finalTokens,已 clamp &gt;=0)
     * @param compressionRate 压缩率(百分比,保留 1 位小数)
     * @param byRule          规则显示名 → 该规则节省的 token 数
     */
    record PerPromptResult(
            String id,
            String source,
            int originalTokens,
            int finalTokens,
            int tokensSaved,
            double compressionRate,
            Map<String, Integer> byRule
    ) {}

    /**
     * 数据集整体聚合指标。
     */
    record OverallStats(
            int sampleCount,
            long totalOriginalTokens,
            long totalFinalTokens,
            long totalTokensSaved,
            double avgCompressionRate,
            double medianCompressionRate,
            double minCompressionRate,
            double maxCompressionRate,
            double avgTokensSavedPerPrompt
    ) {}

    /**
     * 单条规则在整个数据集上的贡献。
     */
    record RuleContribution(
            String ruleName,
            long totalTokensSaved,
            long triggeredCount,
            double avgTokensSavedWhenTriggered
    ) {}

    /**
     * 单个语言分组的聚合结果。
     *
     * overall / byRule / perPrompt 三个字段的结构与非分组时完全一致,
     * 只是作用范围收窄到本组样本,便于前端按组独立渲染。
     *
     * @param groupId     语言组 id(zh / en / ...)
     * @param label       人读标签,同时用作前端板块标题
     * @param sampleCount 本组样本数
     * @param overall     本组整体聚合指标
     * @param byRule      本组按规则贡献(按 totalTokensSaved 降序)
     * @param perPrompt   本组逐条样本明细
     */
    record GroupResult(
            String groupId,
            String label,
            int sampleCount,
            OverallStats overall,
            List<RuleContribution> byRule,
            List<PerPromptResult> perPrompt
    ) {}
}
