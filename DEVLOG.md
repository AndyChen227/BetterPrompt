  # BetterPrompt 开发日志

> 持续记录项目从 0 到 1 的搭建过程。
>
> 使用规则：
> - 每完成一个真实能力，补一条记录
> - 每遇到关键设计选择，记录在"决策日志"
> - 每发现风险或阻塞，记录在"风险与阻塞"
> - 所有新增或修改代码必须补充清晰中文注释

---

## 当前状态快照

（每次更新都要更新这一栏）

- 当前版本：文档 v1.9.1 / git tag v1.1.7（两套编号体系独立递增、互不对应，见决策日志 2026/5/1）
- 当前阶段：已完成 v1.7.0 OpenAI client refactor、v1.8.0 离线评测 harness + Page 5 Benchmark、v1.8.1 双语支持第一步 ChineseFillerRemovalRule、v1.9.0 共享 `SentenceSplitter` 分句层，以及 v1.9.1 ASCII-only 定义泄漏修复。
- 已完成模块数：16/16（Level 1 + Level 2 + Quality Check + AI Generate + Sentence Budget + Duplicate Sentence Remover + Case Normalizer + Duplicate Phrase Reducer + Protected Text Safety Layer + Constraint Deduplicator + Instruction Conflict Detector + Chinese Filler Removal）
- 默认启用规则数：前端默认 14/16 enabled；`SentenceBudgetRule` 和 `LengthControlRule` 保持注册与可见，但默认关闭，避免普通优化流程意外 hard truncation。
- Safety update：`FillerRemovalRule` now uses `ProtectedTextProcessor`，Markdown fenced code blocks、inline code、quoted text 会被保护，protected regions 外部 filler 仍可删除。
- OpenAI 调用架构：OpenAI HTTP 调用已集中到 `OpenAiChatClient`；AI Prompt Generator 和 Quality Check 不再各自维护 OpenAI HTTP / JSON helper。
- Quality Check hardening：`/api/compare` validates request fields before casting，评分 JSON 继续使用 Jackson `ObjectMapper` / `JsonNode` 解析，scoring 请求使用 `temperature = 0.0` 降低评分波动。
- v1.8.0 Benchmark 能力：新增 `@SpringBootTest + @Tag("benchmark")` 离线评测 harness，autowire 真实 `RuleEngine` 把优化器当黑盒批量跑 `benchmark/dataset/prompts.json`，产出 `benchmark-results.json` 和 `benchmark-report.md`；前端新增只读 Page 5 Benchmark，展示 overall / byRule / perPrompt 三层数据，负压缩率标红。全程零侵入，只新增 test 代码与前端 static 文件，未改动任何 `src/main` 下规则 / 引擎 / model。
- v1.8.0 关键发现：4 条英文压力样本平均压缩率约 22.1%；16 条真实中文 prompt 平均压缩率 0.0%、总节省 0 token、15 条规则全部 triggeredCount=0。原因是现有规则库英文中心：filler / semantic / format 词表是英文、句子切分用 `.?!` 而中文用 `。？！`、多处分词依赖 `split("\\s+")` 而中文无空格。结论：优化器在为它设计的英文输入上有效，对真实中文输入几乎不工作。
- 新方向：项目定位从"英文 prompt 优化器"正式扩展为"中英双语 prompt 优化器"；多语言支持从路线图低优先级项提升为当前最高优先级；实施策略为新建独立中文规则类（不改造现有英文规则类），保持单一职责和"加规则只动 `RuleRegistryConfig`"的架构风格；第一步先做中文版 Filler Removal，用它把中文压缩率从 0 顶起来作为验证。
- v1.8.1 双语能力第一步已落地：新增 `ChineseFillerRemovalRule`（Level 1），独立于英文 `FillerRemovalRule`，未改造任何现有规则。规则入口做语言门控（检测 `一-鿿` 汉字），纯英文输入自动 no-op；按 aggressiveness 三档累积清理（LOW=独立客套/开场/结尾谢意；MID=+句首礼貌前缀；HIGH=+礼貌壳拆解）；设"绝对不删清单"避开含语义/指令意图的表达（我不会、不要给我答案、我学的是java、提示我一下 等）。16 条真实中文 prompt 平均压缩率从 0.0% 提升到 **3.6%**，Chinese Filler Removal 在 3/16 条上触发、触发时平均省 5 token、单条最高压缩率 32.1%。这是真实中文 prompt 上的诚实数字（对比 v1.8.0 英文压力样本的 22.1%），说明真实中文本身比英文简洁、客套少，中文优化天花板天然低于英文。
- v1.8.3 benchmark 按语言分组升级：数据集扩展为 16 条 real-zh + 4 条 stress-en，按 source 前缀映射分组（real-zh→zh、stress-en→en，预留将来的 real-en 真实英文组）；`BenchmarkHarness` 升级为分组聚合，输出 `groups` 结构（每组独立 overall / byRule / perPrompt）并把全量合计单独放 `totalOverall`，报告同步分组输出；Page 5 升级为分组展示——每组独立统计卡 / 规则贡献图 / 可折叠明细表，英文合成组强制标注"合成样本，用于验证规则触发，不代表真实场景表现"，明细表默认按压缩率降序、零变化行弱化、负值保留红色警示、默认折叠；兼容旧版非分组 JSON 结构降级为单组渲染。当前分组结果：中文真实组 3.6%（诚实基线），英文合成组 38.0%（仅验证用途）。真实数据与合成压力样本严格分开统计、展示、解读，两组数字绝不混合报告。本次只改 `prompts.json` / `BenchmarkHarness.java` / 前端三件套，未动任何 rule / engine / model / `DefaultRuleConfigs` 规则配置。
- v1.8.4 可信度清理：删除根目录误提交的 `tatus` 文件；`.gitattributes` 增加 `* text=auto` 消除跨平台 CRLF 噪音；Spring Boot 3.2.12 升级到 3.5.16，与 README 徽章 / Tech Stack / 简历三处已写的 3.5 对齐；新增 `ChineseFillerRemovalRuleTest`（9 个测试），补上全项目唯一的规则测试空洞，总测试数 83 → 92。本版本不新增任何用户侧功能，规则与业务代码一行未改。
- v1.9.0 共享分句层：新增 `SentenceSplitter`（`optimizer/util/`，与 `ProtectedTextProcessor` 同级的 utility layer，不是 pipeline rule、不实现 `Rule` 接口、无前端规则卡片），消除 5 处逐字重复的内联分句正则 `[^.!?]+[.!?]?`；终止符集合从 ASCII `.!?` 扩展到 `.!?。！？；`，`DuplicateSentenceRemoverRule` / `ConstraintDeduplicatorRule` / `OutputFormatDeduplicatorRule` / `InstructionConflictDetectorRule` / `SentenceBudgetRule` 五条规则一次性获得中文分句能力。`SentenceBudgetRule` 同时收敛了第二套 ASCII-only 终止符判定（省略号拼接的 `endsWith(".")/("?")/("!")` 改走 `SentenceSplitter.isTerminator`），中英省略号形态不再分叉。过程中发现并修复两个"切分不守恒"回归（全角终止符被丢弃、U+3000 被复制），确立无损不变量与 splitTrimmed 两条成文契约。新增 `SentenceSplitterTest`（20）与 `SentenceBudgetRuleTest`（11），总测试数 92 → 123。
- v1.9.1 纯正确性修复：修复三类"ASCII-only 定义泄漏到中文路径"的缺陷。（1）`ProtectedTextProcessor` 的引号判定按"开闭符号是否同形"分 A/B 两类——A 类无歧义引号对（`「」` `『』` `《》` `“”`）完全跳过边界检查，B 类同形引号（`"` 和 `'`）保留边界启发式并把白名单扩展到 CJK 汉字 / CJK 标点 / 全角字符三个区段；`‘’` 因 `’` 在英文中兼任撇号（don't / isn't）作为例外留在 B 类。（2）A 类改用就近配对，避免一个漏打的开符号让后文整段被当作受保护区而对规则免疫。（3）`SentenceSplitter` 新增 `WHITESPACE = "\p{javaWhitespace}"` 与 `TERMINATOR_CLASS` 两个公开常量，接入 5 处语言无关的归一化点和 `ChineseFillerRemovalRule` 的全部正则，把 v1.9.0 建立的"唯一定义"原则从谓词层覆盖到正则层。总测试数 123 → 135。**benchmark 上的收益与代价均为 0**，已用 A/B 实验证明（见里程碑 v1.9.1）。
- 中文能力现状：5 条规则已能正确分中文句，但各规则的 `FORMAT_PATTERNS` / `CONSTRAINT_PATTERNS` / `INSTRUCTION_PATTERNS` 仍全是英文词表，纯中文输入的召回率依然是 0。分句是必要条件不是充分条件——这是接入 `SentenceSplitter` 之后最大的剩余缺口，也是下一版的主攻方向。
- 下一步：把英文 pattern 表扩为中英双语（当前最大缺口）；扩大 benchmark 中文样本集；评估中文版 Semantic Compressor；Structured Prompt Compressor、本地规则语料库扩展、JSON-like blocks / Markdown tables 保护继续保留在候选池。

---

## 项目里程碑

### ✅ v1.0.0 — 框架搭建（2026/3/25）

产出：
- 完整 Spring Boot 项目结构
- Rule 接口 + RuleEngine 流水线框架
- 7个规则类（全部 Mock 占位符实现）
- 基础前端页面可访问
- POST /api/optimize 接口跑通

关键设计：
- Strategy 模式：每个 Rule 是独立策略
- Chain of Responsibility：RuleEngine 串联所有规则
- RuleRegistryConfig：新增规则只改一个文件

状态：框架跑通，算法全是占位符

---

### ✅ v1.0.0 — 真实算法实现（2026/3/26）

产出：
- InputCleanerRule：aggressiveness 参数真实生效
  LOW=只删强寒暄 / MID=加删please类 / HIGH=加删软开头+filler词
- TaskAnalyzerRule：真实关键词分类
  CODING/EXPLAIN/DEBUG/WRITING/COMPARE
  复杂度按词数判断：<15=LOW / 15-40=MEDIUM / >40=HIGH
- SemanticCompressorRule：compressionLevel 参数真实生效
  LOW=8组 / MID=19组 / HIGH=29组替换规则
- StructureMinimizerRule：四步清理逻辑（已是最完整实现）
- LengthControlRule：maxWords 参数真实截断
- FormatControlRule：8组格式符替换
- RedundancySuppressorRule：12种结尾废话正则匹配

状态：所有参数真实生效，算法有真实逻辑

---

### ✅ v1.1.0 — Prompt Generator（2026/3/27）

产出：
- TemplatePromptGenerator：45+模板，覆盖5种任务x3种废话程度
- AiPromptGenerator：占位符，TODO接入Claude API
- GET /api/generator/prompt 接口
- 前端 Generator 面板（Task Type + Verbosity 下拉 + Generate按钮）
- AI Generate 按钮置灰，hover显示 "Coming Soon"

状态：模板生成可用，AI生成待接入

---

### ✅ v1.2.0（tag v1.0.4） — UI 重构（2026/3/31）

产出：
- 经典 Google Material Design 风格
- 三页 SPA：Input & Config / Pipeline 详情 / Final Result
- Pipeline 每步展开显示：参数说明 + Before/After diff + 改动清单
- 右侧策略面板：每条规则可独立开关 + LOW/MID/HIGH 切换
- ℹ 弹窗：每条规则点击查看详细说明 + 示例 + 未来计划
- Token 统计卡片 + 贡献度柱状图（原生 canvas）

状态：UI 重构进行中

---

### ✅ v1.3.0 — Quality Check 功能（2026/4/4）

产出：
- `POST /api/compare` 接口
- `QualityComparisonController`：OpenAI gpt-4o-mini 并行回答生成 + 三维度打分（切题性/信息密度/表达清晰度）+ Token 效率比计算
- `QualityComparisonResult`：完整结果模型（6个维度分、综合分、naturalSummary、optimizationScore、verdict）
- 前端第四页 Quality Check：两列回答对比 + 维度进度条 + AI 自然语言分析卡片 + Token Efficiency Gain 展示
- 第三页由 "Final Result" 改名为 "Token Analysis"

状态：Quality Check 全链路上线，含后端 OpenAI 调用和前端可视化

---

### ✅ v1.4.0 — AI Generate 功能上线（2026/4/7）

产出：
- `AiPromptGenerator`：接入 OpenAI gpt-4o-mini，实现 `generate(taskType, verbosity)` 方法
  - 英文 system prompt，明确要求输出英文 prompt，按 HIGH/MEDIUM/LOW 控制冗余风格
  - 英文 user message：`"Generate a {taskType} prompt with verbosity level {verbosity}."`
  - 用 `java.net.http.HttpClient` 调用，复用与 `QualityComparisonController` 完全一致的 JSON 构造和解析逻辑
  - 异常时返回 `"AI generation failed: " + 错误信息`
- `AI Generate` 按钮激活：移除 `disabled`，加入 confirm 确认弹窗（`"Generate a prompt using AI? This may take a few seconds."`）
- 生成结果为英文 prompt，覆盖5种任务类型 × 3种 verbosity

状态：AI Generate 全链路上线，与 Quality Check 共享 OpenAI API key

---

### ✅ v1.4.1–v1.4.2 — Punctuation Normalizer + Number Normalizer（2026/4/15）

产出：
- `PunctuationNormalizerRule`：三步正则实现
  - `!{2,}` → `!` 压缩重复感叹号
  - `\?{2,}` → `?` 压缩重复问号
  - `\.{4,}` → `...` 规范省略号
- `NumberNormalizerRule`：完整位权解析器
  - 支持 ones / tens / hundred / thousand / million 任意组合
  - 两阶段处理：百分比优先（`fifty percent` → `50%`），再处理普通数字（`two hundred and fifty three` → `253`）
- 两条新 Rule 注册在 `RuleRegistryConfig.java`，位置：StructureMinimizerRule 之后、LengthControlRule 之前（执行顺序 5、6）
- 同步更新：PRODUCT.md / FEATURES.md（新增 2.5、2.6 章节）/ README.md / DEVLOG.md

状态：两条新 Rule 全链路上线

---

### ✅ v1.4.3 — 规则合并：FillerRemovalRule（2026/4/20）

产出：
- 新建 FillerRemovalRule（Level 1），合并原 InputCleanerRule（Level 1）和
  RedundancySuppressorRule（Level 2）
- 单参数 aggressiveness (0-100)，三档 LOW/MEDIUM/HIGH 累积式控制
  开头清理 + 中间 filler 清理 + 结尾客套清理
- 删除 InputCleanerRule.java 和 RedundancySuppressorRule.java 两个旧文件
- 在 SemanticCompressor / FormatControl / StructureMinimizer / PunctuationNormalizer
  四个类注释中新增 "Scope boundary" 段，明确各规则的职责边界
- 同步更新前端 index.html 和 app.js（卡片合并、state.rules、RULE_ORDER、RULE_INFO）
- 同步更新 PRODUCT.md / FEATURES.md / README.md

状态：规则总数 9 → 8，职责边界清晰化

---

### ✅ v1.5.0 — 真实 BPE Tokenizer 接入 + MOCK 标注清理（2026/4/25）

产出：
- `TokenCounter` 重写：接入 jtokkit 1.1.0（OpenAI tiktoken 的 Java 移植版），
  采用 `o200k_base` 编码器，与项目实际调用的 gpt-4o-mini 完全对齐
- 静态初始化块加载 `Encoding` 单例，应用启动时一次性建好 BPE 词表，
  后续 `count()` 调用零延迟、线程安全
- 新增 `TokenCounter.wordCount(String)`：保留原"按词数计数"语义，
  专供"逻辑判断"场景使用（任务复杂度判断、长度截断 budget），
  与 BPE token 数解耦
- 新增 `TokenCounter.getEncodingName()`：返回当前编码器名，便于调试
- `TaskAnalyzerRule`：复杂度判断（阈值 15/40）改用 `wordCount(inputText)`，
  避免 BPE token 数虚高导致复杂度标签偏移
- `LengthControlRule`：截断判断（maxWords budget）改用 `wordCount(inputText)`，
  避免 BPE token 数虚高误触发截断；`tokensBefore`/`tokensAfter` 仍用真实
  BPE 数值供前端显示
- 新增 Maven 依赖：`com.knuddels:jtokkit:1.1.0`（纯 Java、无 native 依赖）
- 验证：`"Hello world!"` 旧版报 2 词 → 新版报 3 token（`!` 单独切分），
  与 o200k_base 行为一致
- 清理全部残留 `[MOCK]` 标注：`LengthControlRule`、`FormatControlRule` 类头注释
  改为 "Real Implementation"，change 消息统一用规则 ID 前缀（`[lengthControl]`、
  `[formatControl]`）；FEATURES.md 同步清理 13 处 MOCK 标记
- 文档版本号体系统一至标准三段式 major.minor.patch（git tag 历史 v1.0.4 / v3.0 保留）

状态：BPE token 计数全链路上线，"逻辑用词数 + 显示用 BPE"语义干净分离

---

### ✅ v1.5.1 — SentenceBudgetRule 上线（2026/4/27）

产出：
- 新增 `SentenceBudgetRule`（Level 2），通过 `maxSentences` 参数控制最多保留句子数
- 默认 `maxSentences=3`，传入 ≤ 0 时自动回退为默认值
- 使用简单英文句子切分规则，句末标点包括 `.`, `?`, `!`
- 当句子数超过限制时，保留前 N 个完整句子并追加 `...`
- `RuleRegistryConfig` 中 Level 2 执行顺序更新为：`SentenceBudgetRule → LengthControlRule → FormatControlRule`
- `LengthControlRule` 保留为最终 maxWords 硬兜底规则，只更新注释和 description，不改变原有截断逻辑
- 前端同步新增 `sentenceBudget` 配置、`RULE_ORDER`、`RULE_LEVEL`、`RULE_INFO`
- `index.html` 新增 Sentence Budget 规则卡片和 `maxSentencesInput`
- Level 2 UI 规则数量从 2 rules 更新为 3 rules

状态：SentenceBudgetRule 全链路上线，后端 `/api/rules` 可返回 `sentenceBudget`，前端可配置并执行

---

### ✅ v1.5.2 — DuplicateSentenceRemoverRule 上线（2026/4/30）

产出：
- 新增 `DuplicateSentenceRemoverRule`（Level 1），用于删除 prompt 中完全重复的完整句子
- 默认忽略大小写进行重复判断（`caseInsensitive=true`）
- 默认保留第一次出现的句子（`keepFirst=true`）
- 使用简单英文句子切分规则，句末标点包括 `.`, `?`, `!`
- normalize 过程包括 trim、折叠多余空白、去除句尾标点、按配置转小写
- 使用 `LinkedHashSet` 保持原始句子顺序并检测重复
- `RuleRegistryConfig` 中 Level 1 执行顺序更新为：`StructureMinimizerRule → DuplicateSentenceRemoverRule → PunctuationNormalizerRule`
- 前端同步新增 `duplicateSentenceRemover` 配置、`RULE_ORDER`、`RULE_LEVEL`、`RULE_INFO`
- `index.html` 新增 Duplicate Sentence Remover 规则卡片
- Level 1 UI 规则数量从 6 rules 更新为 7 rules

验证：
- 输入：`Explain arrays. Explain arrays. Give one example.`
- 输出：`Explain arrays. Give one example.`
- `/api/rules` 可返回 `duplicateSentenceRemover`
- Page 1 / Page 2 / Page 3 均可正常显示该 rule

状态：DuplicateSentenceRemoverRule 全链路上线

---

### ✅ v1.5.3 — CaseNormalizerRule 上线（2026/4/30）

产出：
- 新增 `CaseNormalizerRule`（Level 1），用于保守修复明显全大写 prompt
- 默认 `uppercaseRatioThreshold=0.9`，只有大写英文字母比例足够高时才触发
- 默认 `minLetters=8`，避免短缩写如 SQL / API 被误处理
- 只统计英文字母，忽略数字、空格和标点
- 转换逻辑为 sentence case：整体转小写，再将文本开头和 `.`, `?`, `!` 后的第一个英文字母转为大写
- `RuleRegistryConfig` 中 Level 1 执行顺序更新为：`FillerRemovalRule → CaseNormalizerRule → TaskAnalyzerRule`
- 前端同步新增 `caseNormalizer` 配置、`RULE_ORDER`、`RULE_LEVEL`、`RULE_INFO`
- `index.html` 新增 Case Normalizer 规则卡片
- Level 1 UI 规则数量从 7 项更新为 8 项

验证：
- 输入：`PLEASE EXPLAIN HOW ARRAYS WORK. GIVE ONE EXAMPLE.`
- 输出：`Please explain how arrays work. Give one example.`
- 普通混合大小写输入如 `Explain REST API and JSON parsing.` 不会被处理
- `/api/rules` 可返回 `caseNormalizer`
- Page 1 / Page 2 / Page 3 均可正常显示该 rule

状态：CaseNormalizerRule 全链路上线

---

### ✅ v1.5.4 — DuplicatePhraseReducerRule 上线（2026/4/30）

产出：
- 新增 `DuplicatePhraseReducerRule`（Level 1），用于删除同一句内部连续重复出现的词或短语
- 默认 `maxPhraseLength=3`，第一版仅检测 unigram、bigram、trigram
- 默认 `caseInsensitive=true`，比较时忽略大小写，输出时保留第一次出现片段的原始文本
- 只处理连续重复片段，不处理非连续重复或语义相似短语
- 支持例子：`simple simple` → `simple`
- 支持例子：`step by step step by step` → `step by step`
- `RuleRegistryConfig` 中 Level 1 执行顺序更新为：`DuplicateSentenceRemoverRule → DuplicatePhraseReducerRule → PunctuationNormalizerRule`
- 前端同步新增 `duplicatePhraseReducer` 配置、`RULE_ORDER`、`RULE_LEVEL`、`RULE_INFO`
- `index.html` 新增 Duplicate Phrase Reducer 规则卡片
- Level 1 UI 规则数量从 8 项更新为 9 项

验证：
- 输入：`Explain this step by step step by step.`
- 输出：`Explain this step by step.`
- `/api/rules` 可返回 `duplicatePhraseReducer`
- Page 1 / Page 2 / Page 3 均可正常显示该 rule

已知显示问题：
- 当前前端 Before/After diff 对重复短语删除的高亮可能不够完整，例如可能只高亮部分重复词
- 该问题属于前端 diff visualization 问题，不影响后端 Rule 输出正确性

状态：DuplicatePhraseReducerRule 全链路上线

---

### ✅ v1.5.5 — Protected Text Safety Layer（2026/5/3）

产出：
- 新增 `ProtectedTextProcessor` 工具类，位置：`src/main/java/com/betterprompt/betterpromptbyandyy2/optimizer/util/ProtectedTextProcessor.java`
- 当前保护范围：
  - Markdown fenced code blocks（triple backticks）
  - inline code（single backticks）
- 已接入以下高风险文本转换规则：
  - `CaseNormalizerRule`
  - `StructureMinimizerRule`
  - `DuplicateSentenceRemoverRule`
  - `DuplicatePhraseReducerRule`
  - `PunctuationNormalizerRule`
  - `NumberNormalizerRule`
  - `SemanticCompressorRule`
- 这些规则现在只转换 protected regions 之外的普通自然语言文本；protected regions 之外的文本仍可正常优化
- protected code regions 保持 byte-for-byte unchanged
- `ProtectedTextProcessor` 是共享 safety utility，不是前端可见规则卡片，也不是独立 pipeline rule
- 当前不保护 quoted text、未 fenced 的 JSON-like blocks、Markdown tables 或 custom delimiters
- 新增单元测试：
  - `ProtectedTextProcessorTest`
  - `ProtectedMarkdownPipelineTest`
  - `StructureMinimizerRuleTest`
  - `DuplicateSentenceRemoverRuleTest`
  - `PunctuationNormalizerRuleTest`
  - `CaseNormalizerRuleTest`
  - `NumberNormalizerRuleTest`
  - `SemanticCompressorRuleTest`
  - `DuplicatePhraseReducerRuleTest`

本地测试说明：
- Focused protected Markdown regression suite passes
- `mvn -DskipTests compile` passes
- Full `mvn test` 当前被既有 Spring context test 阻塞，因为环境缺少 `OPENAI_API_KEY`；该问题与 protected text change 无关

设计决策：
- v1.5.5 采用共享 utility layer，而不是新增一个普通 pipeline rule
- 原因：当前 `Rule` interface 只传递 `String input/output`，不携带 shared pipeline context，普通 Protector/Restorer rule 无法安全地跨规则保存 protected state
- 后续可继续扩大 protected text 范围，优先评估 quoted text、JSON-like blocks、Markdown tables

状态：Protected Text Safety Layer 已接入七个高风险 Level 1 文本转换规则

---

### ✅ v1.5.6 — OutputFormatDeduplicatorRule 上线（2026/5/6）

产出：
- 新增 `OutputFormatDeduplicatorRule`（Level 2），位置：`src/main/java/com/betterprompt/betterpromptbyandyy2/optimizer/level2/OutputFormatDeduplicatorRule.java`
- 用于删除重复输出格式要求，同时保留每种格式类型第一次出现的要求
- 当前支持格式类型：
  - `BULLET_LIST`
  - `NUMBERED_LIST`
  - `TABLE`
  - `JSON`
  - `MARKDOWN`
  - `CODE_BLOCK`
- 使用 `ProtectedTextProcessor`，不会删除 Markdown fenced code blocks 或 inline code 内的格式指令文本
- `RuleRegistryConfig` 中 Level 2 执行顺序更新为：`OutputFormatDeduplicatorRule → SentenceBudgetRule → LengthControlRule → FormatControlRule`
- 前端新增 Level 2 规则卡片、`state.rules`、`RULE_ORDER`、`RULE_LEVEL`、`RULE_INFO`
- 新增 `OutputFormatDeduplicatorRuleTest`

验证：
- 输入：`Explain recursion. Please use bullet points. Answer as a list. Give me bullet points.`
- 输出：`Explain recursion. Please use bullet points.`
- 已覆盖 bullet list、numbered list、table、JSON、不同格式不互删、protected fenced code block、inline code 测试

边界：
- 第一版是规则匹配，不是 AI 语义级去重
- 不做格式冲突检测，例如 JSON 和 bullet points 可以同时保留
- 不删除不同 format type 之间的要求

状态：OutputFormatDeduplicatorRule 后端、前端、测试与文档已接入

---

### ✅ v1.5.7 — Pipeline Stability Cleanup

产出：
- `RuleEngine` 增加 rule-level try-catch
- 单条 rule 失败时生成 `status="error"` 的 `StepResult`，`currentText` 保持不变，后续 rule 继续执行
- `RuleConfig` 新增 `getBooleanParam(String key, boolean defaultValue)`
- `DuplicateSentenceRemoverRule` / `DuplicatePhraseReducerRule` 复用统一 boolean 参数读取
- `TaskAnalyzerRule` description 修正，不再暗示会 append metadata tag
- `FormatControlRule` 接入 `ProtectedTextProcessor`，只处理 code 外部文本
- `StructureMinimizerRule` change messages 统一添加 `[structureMinimizer]` 前缀
- Page 3 Token Analysis UI 精简：`Run Quality Check` 移到顶部，删除底部 `Optimize Again` / `New Prompt`

验证：
- Maven wrapper compile BUILD SUCCESS
- 页面可正常启动和优化

状态：Pipeline Stability Cleanup 已完成，未新增新 rule

---

### ✅ v1.5.8 — Constraint Deduplicator Rule

产出：
- 新增 `ConstraintDeduplicatorRule`（Level 2），ruleId = `constraintDeduplicator`，ruleName = `Constraint Deduplicator`
- 支持 `CONCISE` / `DETAILED` / `STEP_BY_STEP` / `SIMPLE` / `EXAMPLES` 五类输出约束
- 使用 sentence-level 去重：每类约束保留第一次出现的句子，删除后续重复约束句
- 接入 `ProtectedTextProcessor`，只处理 Markdown fenced code blocks 和 inline code 外部文本，protected regions byte-for-byte unchanged
- `RuleRegistryConfig` 注册顺序：`OutputFormatDeduplicatorRule → ConstraintDeduplicatorRule → SentenceBudgetRule → LengthControlRule → FormatControlRule`
- 前端新增 Constraint Deduplicator rule card，并同步 `state.rules`、`RULE_ORDER`、`RULE_LEVEL`、`RULE_INFO`
- 新增测试 `ConstraintDeduplicatorRuleTest`
- 验证结果：compile BUILD SUCCESS，rule test passed

验证 prompt：
`Explain recursion. Be concise. Keep it short. Make the answer brief. Give examples. Include examples. Explain step by step. Show each step.`

期望输出：
`Explain recursion. Be concise. Give examples. Explain step by step.`

状态：Constraint Deduplicator 已加入 Level 2，重复输出约束要求会保留首个、删除后续重复项。

---

### ✅ v1.5.9 — Instruction Conflict Detector Rule

产出：
- 新增 `InstructionConflictDetectorRule`（Level 2），ruleId = `instructionConflictDetector`，ruleName = `Instruction Conflict Detector`
- 第一版只检测冲突，不自动删除、不自动改写 prompt
- `outputText == inputText`，`tokensSaved = 0`
- 支持三组冲突：
  - `CONCISE` vs `DETAILED`
  - `ONE_SENTENCE` vs `STEP_BY_STEP`
  - `JSON` vs `MARKDOWN`
- 使用 Pattern-based detection，不依赖 LLM
- 接入 `ProtectedTextProcessor`，只检测 Markdown fenced code blocks 和 inline code 外部文本
- `RuleRegistryConfig` 注册顺序：`OutputFormatDeduplicatorRule → ConstraintDeduplicatorRule → InstructionConflictDetectorRule → SentenceBudgetRule → LengthControlRule → FormatControlRule`
- 前端新增 Instruction Conflict Detector rule card，并同步 `state.rules`、`RULE_ORDER`、`RULE_LEVEL`、`RULE_INFO`
- 新增并更新 `InstructionConflictDetectorRuleTest`

验证：
- Maven compile BUILD SUCCESS
- targeted test passed
- 页面综合 prompt 可检测三组冲突：`Be concise. Give a detailed explanation. Answer in 1 sentence. Explain step by step. Respond in JSON. Use Markdown format.`

当前行为：
- prompt 不被修改
- changes 中记录 `CONCISE 与 DETAILED`、`ONE_SENTENCE 与 STEP_BY_STEP`、`JSON 与 MARKDOWN`
- tokens saved = 0

未来升级方向：
- Detector → Resolver：从“提示冲突”升级为“给出解决建议”
- Severity scoring：给冲突分 LOW / MEDIUM / HIGH
- Suggestion mode：提供合并后的建议表达，但不直接改用户 prompt
- More conflict pairs：`FORMAL` vs `CASUAL`、`BEGINNER` vs `EXPERT`、`NO_MARKDOWN` vs `MARKDOWN`、`NO_CODE` vs `PROVIDE_CODE`
- 本地 conflict pattern corpus：继续扩大固定 patterns 覆盖范围，保持离线、可解释、可测试

状态：Instruction Conflict Detector 已加入 Level 2，作为 diagnostic rule 提升 pipeline 可解释性；当前只检测、不自动修改 prompt。

---

### ✅ v1.6.0 — Quoted Text Protection & Page 3 Display Simplification

产出：
- `ProtectedTextProcessor` 新增 quoted text protection。
- 保护范围保留 Markdown fenced code blocks、Markdown inline code，并新增 double quotes / single quotes / curly quotes。
- 避免把 `Don't` 这类 apostrophe 误判为 quote。
- 未闭合 quote 不保护，避免误吞后续正文。
- 引号内文本保持 byte-for-byte unchanged，引号外文本仍可优化。
- 这是共享 safety utility 升级，不是独立 rule，不新增前端 rule card，不改变 rule 注册顺序。
- 更新相关测试，包括 `ProtectedTextProcessorTest`、`CaseNormalizerRuleTest`、`InstructionConflictDetectorRuleTest` 中相关保护场景。
- Page 3 Token Analysis 展示简化：Original Prompt / Optimized Prompt 正文改为纯文本显示。
- 移除 Page 3 正文红色删除线 / 绿色新增高亮，避免视觉误导。
- Page 2 仍保留 rule-level before / after、changes made、tokens saved，作为详细审计视图。

修复的显示问题：
- 旧 Page 3 diff 在 quoted text、重复短语和标点粘连场景下可能把大段文本显示成删除或新增。
- 典型案例：`Please explain this phrase: 'due to the fact that'. Also explain due to the fact that this matters.`
- 当前方案：Page 3 不再尝试做正文 diff，而是展示干净的 original / optimized 纯文本对比。
- 真正的逐 rule 变化仍可在 Page 2 查看。

状态：v1.6.0 完成 quoted text safety layer 升级，并将 Page 3 定位为最终 Token Analysis 总结视图。

---

### ✅ v1.6.1 — Rule Defaults & Robustness Patch

产出：
- Sentence Budget and Length Control now default to disabled in frontend.
- 两条 hard truncation rules 仍保留在 `RuleRegistryConfig`，仍在 UI 中可见，用户需要句子数或词数硬截断时可手动启用。
- `FillerRemovalRule` now respects `ProtectedTextProcessor`，preserving Markdown fenced code blocks、inline code、quoted text while still removing filler outside protected regions.
- `QualityComparisonController` now validates request fields before casting and uses Jackson `ObjectMapper` / `JsonNode` for scoring JSON parsing with safe score reading and clamping.
- 文档清理为当前 15-rule architecture，并明确前端默认 13/15 active rules。
- `SentenceBudgetRule` 和 `LengthControlRule` backend logic intentionally unchanged；仍是 simple hard truncation rules，未来再做 protected-text-aware / importance-aware upgrades。

状态：v1.6.1 是 patch/stability update，未新增 rule，未改变 `RuleRegistryConfig` 注册顺序。

---

### ✅ v1.6.2 — 核心稳定性清理（2026/6/8）

产出：
- 修复 `TaskAnalyzerRule` WRITING vs CODING 分类优先级问题，避免 `Write an email...` 被 broad `write` keyword 抢先归类为 CODING。
- 新增 `RuleConfig.getDoubleParam(String key, double defaultValue)`。
- `CaseNormalizerRule` 改为使用统一 double 参数读取，并删除内部重复 private helper。
- `RuleEngine` 保留 rule-provided `StepResult.status`；只有 status 为空或 blank 时才默认设置为 `"done"`。
- `ProtectedTextProcessor` 新增 `transformOutsideProtectedText(...)`，更准确表达 protected text safety layer 的作用范围。
- `transformOutsideMarkdownCode(...)` 保留为 backward-compatible wrapper。
- 清理 `NumberNormalizerRule` 等 stale protected-text comments，避免把已支持的 code / quote protection 写成 future work。
- 新增 focused regression tests。

验证：
- `TaskAnalyzerRuleTest`
- `CaseNormalizerRuleTest`
- `RuleEngineTest`
- `ProtectedTextProcessorTest`
- targeted regression slice passed
- `mvn -q test`
- `git diff --check`

状态：v1.6.2 核心稳定性清理完成；本版本不新增用户侧功能，主要提升分类可靠性、参数读取一致性、pipeline status 契约一致性和 protected text API 命名清晰度。

---

### ✅ v1.7.0 — OpenAI 调用重构 + Quality Check 稳定性升级（2026/6/15）

产出：
- 新增 `OpenAiChatClient` service，统一负责 OpenAI Chat Completions 调用。
- `OpenAiChatClient` 统一处理 API key 校验、request JSON 构造、HTTP 调用、response JSON 解析和非 200 错误处理。
- `OpenAiChatClient` 使用 `ObjectMapper.writeValueAsString(...)` 构造 request JSON，避免手写 JSON string。
- `OpenAiChatClient` 使用 `objectMapper.readTree(...)` 解析 `choices[0].message.content`，避免手动 `indexOf` 解析 response。
- `AiPromptGenerator` 改为通过构造函数注入 `OpenAiChatClient`。
- `AiPromptGenerator` 不再包含旧的 OpenAI HTTP helper，例如 `HttpClient` / `buildRequestBody` / `extractContent` / `escJson` / `unescJson` / `jsonStringEnd`。
- `QualityComparisonController` 改为通过构造函数注入 `OpenAiChatClient`。
- `QualityComparisonController` 不再包含旧的 OpenAI HTTP helper，例如 `callChat` / `buildRequestBody` / `extractContent` / `escJson` / `unescJson` / `jsonStringEnd`。
- Quality Check 仍保留 `originalAnswer` 和 `optimizedAnswer` 并行生成逻辑。
- Quality Check scoring 请求使用 `temperature = 0.0`，提高评分稳定性。
- `application.properties` 增加或保留 `openai.api.url` 和 `openai.model` 配置，`openai.api.key` 仍通过 `${OPENAI_API_KEY:}` 读取。
- 修复 `OpenAiChatClient` 顶部乱码注释。
- 增强 `QualityComparisonController.rootMessage(Throwable)`，避免错误响应中的 error message 返回 null 或 blank。
- 新增或更新 focused tests：`OpenAiChatClientTest`、`AiPromptGeneratorTest`、`QualityComparisonControllerTest`；v1.6.2 相关 regression tests 保持通过。

验证：
- `git diff --check` exit code = 0。
- 只有 LF/CRLF warning，没有 trailing whitespace / conflict marker 等实际格式错误。
- 当前 shell 下标准 `mvn` 命令不可用，`.\mvnw.cmd -q test` 也无法直接启动。
- 通过本地 wrapper 缓存 Maven 执行测试通过。

状态：
- v1.7.0 OpenAI client refactor 完成。
- 本版本不新增用户侧功能，不改变前端页面和 public API。
- 主要提升 OpenAI 调用代码复用性、JSON 处理可靠性、Quality Check scoring 稳定性和后续维护性。
- 后续可继续进入 Structured Prompt Compressor、protected text expansion、Quality Check 更细粒度评估等方向。

---

### ✅ v1.8.0 — 离线评测 harness + Page 5 Benchmark + 中文覆盖发现（2026/7/1）

产出：
- 新增离线评测 harness：`@SpringBootTest + @Tag("benchmark")` 加载真实 Spring 上下文，autowire 生产环境的 `RuleEngine`，把优化器当黑盒批量跑 `benchmark/dataset/prompts.json`。
- 产出两份评测报告：机器可读的 `benchmark/results/benchmark-results.json`（overall / byRule / perPrompt 三层结构）和人类可读的 `benchmark/results/benchmark-report.md`。
- 前端新增 Page 5 "Benchmark"（只读）：顶部三张卡展示 avg compression rate / total tokens saved / sample count；中间用 Page 3 同一套原生 canvas 画法绘制按规则贡献排序的横向条形图；底部 per-prompt 明细表，对 `compressionRate < 0` 的行用 `--danger` 变量高亮显示。
- 数据通路：将 `benchmark-results.json` 复制到 `src/main/resources/static/benchmark-results.json`，前端 fetch 静态路径，不新增任何 controller；fetch 失败时显示 "尚无评测结果，请先运行 benchmark" 友好提示。
- 零侵入范围界定：本次只新增 `src/test/java/.../benchmark/` 下的评测代码、`benchmark/` 目录下的数据集与产物、以及前端三个 static 文件的增量；未改动任何 `src/main` 下的 rule / engine / optimizer / model 逻辑。
- 配置 `.gitignore`：忽略 `benchmark/results/` 目录（harness 生成物），同时显式保留 `src/main/resources/static/benchmark-results.json`（Page 5 依赖）。

关键发现（这是本次最重要的记录）：
- 4 条英文压力样本（故意造来触发规则）跑 benchmark，平均压缩率 22.1%，`totalTokensSaved = 28`，最大压缩率 40.7%，最小压缩率 -2.6%。
- 16 条真实中文 prompt 跑 benchmark，平均压缩率 0.0%，`totalTokensSaved = 0`，15 条规则全部 `triggeredCount = 0`。
- 根因：现有规则库是英文中心的。
  - filler / semantic compressor / format control / constraint / conflict 词表全部为英文。
  - 句子切分依赖 `.?!` 而中文实际使用全角 `。？！`。
  - `DuplicatePhraseReducerRule`、`LengthControlRule` 等多处分词依赖 `split("\\s+")`，而中文自然文本没有空格分词。
- 结论：优化器在为它设计的英文输入上是有效的（压缩率 ~22%），但对真实中文输入几乎不工作（压缩率 0%）。

决策与新方向：
- 项目定位从"英文 prompt 优化器"正式扩展为"中英双语 prompt 优化器"。
- 多语言支持从路线图的低优先级项，提升为当前最高优先级。
- 实施策略：新建独立的中文规则类（例如 `ChineseFillerRemovalRule`），而不是改造现有英文规则类，以保持每条规则的单一职责，也保留"加规则只改 `RuleRegistryConfig`"的架构风格。
- 第一步：先做中文版 Filler Removal，属于"换词表即可"类改动，风险最低；用它把中文样本的压缩率从 0 顶起来，作为双语能力的第一个可量化验证。

验证：
- 在当前 shell 下用 `.\mvnw.cmd -Dtest=... -Dgroups=benchmark test` 通过本地 wrapper 缓存执行 harness，成功产出 `benchmark-results.json` 与 `benchmark-report.md`。
- Page 5 在浏览器打开 `http://localhost:8080` 后可正常渲染 4-sample 英文评测数据；`compressionRate = -2.6%` 的行确认标红。
- 未运行 harness 时清空 `src/main/resources/static/benchmark-results.json` 可复现"尚无评测结果，请先运行 benchmark"提示，不白屏、不报错。
- 未改动 `src/main/java` 下任何文件；`git diff` 只涉及 `src/test/`、`benchmark/`、`src/main/resources/static/` 与四个 `.md`、`.gitignore`。

状态：
- v1.8.0 离线评测能力和 Page 5 已上线；离线 harness 已明确暴露了现有规则库英文中心的问题；下一版计划实施中文版 Filler Removal 作为双语能力第一步。

---

### ✅ v1.8.1 — ChineseFillerRemovalRule 上线：双语支持第一步（2026/7/8）

产出：
- 新增 `ChineseFillerRemovalRule`（Level 1），位置：`src/main/java/com/betterprompt/betterpromptbyandyy2/optimizer/level1/ChineseFillerRemovalRule.java`；是 BetterPrompt 的第一条中文规则，独立于英文 `FillerRemovalRule`，未改造任何现有英文规则类。
- 规则入口做语言门控：检测输入是否含 `一-鿿` 汉字，纯英文输入直接 no-op 返回，change 日志记录 `未检测到中文,跳过`，不干扰英文链路。
- 参数沿用 `aggressiveness`（0-100，默认 50 = MID），映射 LOW/MID/HIGH 累积式：
  - LOW：独立客套
    - 自谦：我是一个愚蠢的学生 / 我是个笨学生 / 我比较笨 / 我可能问得比较蠢
    - 独立开场：我有一个问题 / 我想问一下 / 我想请教一下 / 请问一下
    - 结尾客套：谢谢 / 谢谢啦 / 谢谢你 / 多谢 / 辛苦了 / 拜托了 / 麻烦了 / 麻烦你了
  - MID：LOW + 句首礼貌前缀（请 / 麻烦 / 劳驾 / 帮我），只在句首或分句开头裁；`麻烦(?!你?了)` 负向前视避免误吃 `麻烦你了`/`麻烦了` 这类结尾客套
  - HIGH：MID + 礼貌包裹壳（你可以X吗 / 可以X吗 / 你知道X吗 / 能不能X / 你能X），拆掉外壳保留中间真实请求 X
- "绝对不删清单"：即使表面像客套，命中即放弃删除，宁可漏删不误伤：
  - 技能/知识状态：我不会 / 我不太懂 / 我对这个知识点完全不熟悉 / 我学的是...
  - 指令类：不要给我答案 / 先不要给我思路和代码 / 提示我一下 / 先自己想一想 / 配合图片 / 一步一步 / 给我思路和公式
- 复用共享 `ProtectedTextProcessor.transformOutsideProtectedText(...)`，fenced code / inline code / quoted text 完全不受影响。
- 残余标点清理最小化：只清理因删除产生的开头/结尾孤立空白与逗号，连续中英文逗号折叠为单个；不做通用标点规范化（避免误伤 `...` 等已有标点）。
- 每处具体删除都写入 changes，格式沿用现有规则风格：`[aggressiveness=TIER] 删除自谦/独立开场/结尾客套/礼貌前缀 或 拆除礼貌壳: '...'`。
- 注册：`RuleRegistryConfig` 中在 `FillerRemovalRule` 之后新增一行 `new ChineseFillerRemovalRule()`；前端 `state.rules` / `RULE_ORDER` / `RULE_LEVEL` / `RULE_INFO` 和 `index.html` 卡片同步；`DefaultRuleConfigs.frontendDefaults()` 同步补上（详见决策日志 2026/7/8 第二条）。
- Level 1 UI 规则数量从 9 rules 更新为 10 rules；前端默认启用规则数从 13/15 更新为 14/16。

评测结果（本次最重要的记录）：
- 在 16 条真实中文 prompt 上跑 benchmark，平均压缩率从 v1.8.0 的 **0.0% 提升到 3.6%**。
- Chinese Filler Removal 在 3/16 条上触发，触发时平均省 5 token，单条最高压缩率 32.1%。
- 这是真实中文 prompt 上的诚实数字（非自造压力样本）。对比 v1.8.0 记录的英文压力样本 22.1%，说明真实中文 prompt 本身就比英文简洁、客套少，中文优化天花板天然低于英文；后续中文规则的价值不能用英文压力样本的数字去期待。

验证：
- 前端手动测试：`我是一个愚蠢的学生,我想问一下,请解释一下递归是什么。谢谢!`（MID）→ `解释一下递归是什么。`，changes 面板显示每处具体删除。
- 首跑 benchmark 时中文规则 `triggeredCount = 0`，一度以为规则失效；排查发现 `DefaultRuleConfigs.frontendDefaults()` 未同步新规则，RuleEngine 把它当 skipped 直接跳过。补齐配置后 3/16 条触发、avg compressionRate 提升到 3.6%。详见决策日志 2026/7/8 第二条。
- `git diff` 影响范围：新增 `ChineseFillerRemovalRule.java`；修改 `RuleRegistryConfig.java`、`DefaultRuleConfigs.java`、前端 `state.rules`/`RULE_ORDER`/`RULE_LEVEL`/`RULE_INFO`/`index.html` 卡片及 style；未改动 `RuleEngine`、`RuleConfig`、`StepResult`、任何现有规则或 optimizer/model 逻辑。

状态：
- 双语支持第一步完成；中文压缩率首次从 0 顶起来（0.0% → 3.6%）。
- 下一步扩大 benchmark 中文样本集，评估中文版 Semantic Compressor / 中文 Sentence 切分器等，把中文压缩率继续顶起来。

---

### ✅ v1.8.2 — UI 视觉重塑：统一设计系统 + 宽屏与布局修复（2026/7/8）

产出：
- 建立统一设计系统，全部落在 `style.css` 顶部的 `:root` CSS 变量层，全站统一引用，不再散落硬编码色值：
  - 配色收敛：单一主色 `--color-primary`（#2563eb），5 档灰阶（近黑标题 / 中灰正文 / 浅灰辅助 / 极浅灰边框 / 页面背景灰），外加双语义色 `--color-success`（绿）/ `--color-danger`（红）各配一个弱底色；退役橙色 / 多种深浅蓝 / 彩色竖条，`--warning*` 别名折叠到 danger。
  - 8px 间距体系：卡片间距、内 padding、区块间距统一走 8 的倍数。
  - 统一圆角与阴影：`--radius`（10px）/`--radius-sm`（6px）+ 单一极淡卡片阴影 `--shadow-sm`，所有卡片 / 按钮 / 输入框共用。
  - 四档字体层级：页面标题 24/700 近黑、卡片与区块标题 15-16/600、正文 14/400 中灰、辅助标签 12-13 浅灰，统计大数字 32/700。
- 全局最大宽度修复：主内容容器加 `--content-max` 1280px 并水平居中，修掉宽屏下 Page 1 内容拉满 2000px+、卡片变扁长条的问题；Page 2-5 单列容器同样居中收敛。
- Page 1 左栏 sticky 修复：左栏（Prompt Generator + 输入框 + Optimize）改为 `position: sticky` + `align-self: flex-start`，右侧 16 条规则滚动时左栏保持可见，修复左右栏高度不匹配；窄屏（≤960px）媒体查询下取消 sticky、改为单列堆叠。
- 逐页收敛：规则卡片统一白底 / 圆角 / 边框 / 淡阴影，移除 Level 1/2 彩色竖条改为小号灰色大写分组标签，档位按钮选中态用主色、未选中白底灰边，禁用规则整卡降透明度；Page 2 步骤状态改用编号圆点 + 灰阶、before/after 保留极低饱和红绿语义底、changes 橙色箭头改中性灰；Page 3/5 统计卡按"大数字 + 小浅灰标签"重排、表格表头小号大写浅灰 + 行 hover 极浅灰、Page 5 负压缩率保留红色警示；Page 4 统一到新变量体系，评分 / 进度条绿红语义保留；导航栏白底 + 底部 1px 分隔线，当前页主色、已完成灰色勾、未到浅灰。

零改动范围界定：
- 本次只改动 `src/main/resources/static/style.css` 一个文件。
- `index.html`（DOM 结构与全部 class 名）、`app.js`（逻辑与内联样式依赖）、任何 Java 代码均一行未动；纯样式值改造，零功能风险。
- 保留全部现有 class 名，`app.js` 中引用的状态类（`.disabled`/`.tier-btn.active`/`.stat-num.blue|green|red`/`.token-pill.*`/`.rule-chip.*`/`.score-*`/`.dim-fill-*`/`.qc-efficiency.*`/`.verdict-*`/`.step-num.*` 等）与 `var(--text-muted)` 变量名均保留可用。

已知残留：
- `drawChart` 的 canvas 柱状图配色（柱主色 `#1a73e8`、底槽 `#f1f3f4`）硬编码在 `app.js` 内，本次纯 CSS 改造不触碰；与新主色 `#2563eb` 存在轻微色差，属可接受范围，后续如需完全对齐需单独动 `app.js`。

状态：
- v1.8.2 UI 视觉重塑完成；建立统一设计系统并修复宽屏拉伸与 Page 1 左右栏高度不匹配。
- 本版本不新增用户侧功能、不改任何后端 / 前端逻辑，可即时回滚（单文件 revert）。

---

### ✅ v1.8.3 — benchmark 按语言分组：真实数据与合成压力样本隔离统计（2026/7/8）

产出：
- 数据集扩展（`benchmark/dataset/prompts.json`）：保留原 16 条 `real-zh` 真实中文 prompt，追加 4 条 `stress-en` 英文合成压力样本（一条客套多、一条全大写、一条重复句、一条重复格式要求），通过 `source` 字段区分。分组按 `source` 语言后缀映射：`real-zh → zh`、`stress-en → en`，预留将来的 `real-en` 真实英文组自然并入 `en`。
- Harness 分组聚合（`BenchmarkHarness.java`）：新增 `aggregateGroups` + `groupIdFor` / `labelFor` + `GroupResult` record；JSON 输出从"单层 overall / byRule / perPrompt"升级为 `groups` 数组（每组独立 `groupId` / `label` / `sampleCount` / `overall` / `byRule` / `perPrompt`，组内字段结构与旧版完全一致），全量合计单独放 `totalOverall` 字段不与分组混淆；`benchmark-report.md` 同步按组各出一节，末尾附全量合计。未改动任何 rule / engine / model，也未改 `DefaultRuleConfigs` 的规则配置内容——分组只是对同一批 per-prompt 结果的后处理聚合。
- Page 5 分组展示（`index.html` / `app.js` / `style.css`）：把原来固定的单套统计卡 / 图 / 表替换为 JS 按 `groups` 渲染的 `#bmGroups` 容器，每组一个板块，含独立统计卡、独立 canvas 规则贡献图（`bmChart-{groupId}`，id 唯一、resize 各自重绘）、可折叠 per-prompt 明细表。英文合成组标题旁强制显示显著说明"合成样本，用于验证规则触发，不代表真实场景表现"。明细表呈现优化（两组通用）：默认按 `compressionRate` 降序（有变化的排前面）、`compressionRate == 0` 的行整行弱化为浅灰、负值保留红色警示、表格默认折叠点击标题展开。
- 兼容降级：`normalizeBenchmarkGroups` 检测到旧的非分组 JSON（根层直接是 overall / byRule / perPrompt）时，包成单个匿名组渲染，不报错、不白屏；空 / 异常数据仍走"尚无评测结果"提示。

方法论（本次最该强调的）：
- 真实数据（real-zh）与合成压力样本（stress-en）严格分开统计、分开展示、分开解读。真实组回答"优化器在真实输入上是否有效"；合成组只回答"规则触发行为是否正确"，是给规则做的单元级健全性验证，不是真实场景表现。
- 两组数字绝不混合报告；合成组在 UI 上强制标注，避免虚高数字误导。
- 当前分组结果：中文真实组 **3.6%**（诚实基线），英文合成组 **38.0%**（仅验证用途）。38.0% 只说明这 4 条压力样本确实把对应规则打着了，不能被读成"优化器有 38% 的效果"。

零改动范围界定：
- 只改动 `benchmark/dataset/prompts.json`、`src/test/.../benchmark/BenchmarkHarness.java`、前端 `index.html` / `app.js` / `style.css`。
- 未改动任何 optimizer 规则类、`RuleEngine`、model 类，也未改 `DefaultRuleConfigs.frontendDefaults()` 的规则配置内容；16 条规则的执行与统计与分组前完全一致。

状态：
- v1.8.3 评测体系按语言分组升级完成；真实 vs 合成隔离成为评测可信度的前提。
- 本版本不新增用户侧规则，只增强既有 Benchmark 模块的聚合与展示口径。

---

### ✅ v1.8.4 — 仓库可信度清理：误提交文件 / 换行符 / 版本一致性 / 规则测试补齐（2026/8/3）

产出：
- 删除根目录误提交的 `tatus` 文件：某次 `git status` 命令打错导致的输出重定向产物（40KB / 639 行），自 2026/5/22 起一直躺在仓库根目录。属于纯垃圾文件，无任何代码引用。
- `.gitattributes` 增加 `* text=auto`：统一换行符处理，消除跨平台 CRLF 噪音。此前在 Linux / Mac 上 clone 会显示 8 个文件被修改、6914 行增删，而实际内容零变化——对第一次打开仓库的人来说，这是"项目没人维护"的强信号。
- Spring Boot 3.2.12 升级到 3.5.16：修复 `pom.xml` 与 README 徽章 / Tech Stack 表格 / 简历三处均写 3.5 的版本不一致问题。零代码改动，83 个测试全部通过。
- 新增 `ChineseFillerRemovalRuleTest`（9 个测试）：补上全项目唯一的规则测试空洞——`ChineseFillerRemovalRule` 是 v1.8.1 的核心新规则，此前没有任何单元测试。覆盖 LOW / MID / HIGH 三档累积行为、语言门控（纯英文 no-op）、`麻烦(?!你?了)` 负向前视边界、"绝对不删清单"命中即放弃。规则本身一行未改，测试全部通过，总测试数 83 → 92。

零改动范围界定：
- 本次只删除一个误提交文件、改 `.gitattributes` 与 `pom.xml` 的 parent version、新增一个测试类。
- `src/main` 下任何 rule / engine / optimizer / model 一行未动；前端 `index.html` / `app.js` / `style.css` 一行未动；`RuleRegistryConfig` 注册顺序、`DefaultRuleConfigs` 规则配置、benchmark 数据集与产物均未改动。
- 用户侧行为、API 契约、页面表现与 v1.8.3 完全一致。

状态：
- v1.8.4 是纯可信度清理版本，不新增任何用户侧功能。
- 三类"公开仓库减分项"（误提交垃圾文件、换行符噪音、文档与代码版本不一致）已清零，核心新规则也不再是零测试覆盖。
- 下一步回到中文能力主线：中文 Semantic Compressor、中文 Sentence 切分器（`.?!` 扩展为 `。？！`）、扩大 benchmark 中文样本集。

---

### ✅ v1.9.0 — SentenceSplitter 共享分句层：5 条规则一次性获得中文分句能力（2026/8/4）

产出：
- 新增 `SentenceSplitter`，位置：`src/main/java/com/betterprompt/betterpromptbyandyy2/optimizer/util/SentenceSplitter.java`。与 `ProtectedTextProcessor` 同属共享 utility layer——不是 pipeline rule、不实现 `Rule` 接口、不在 `RuleRegistryConfig` 注册、无前端规则卡片，因此不改变规则总数（仍为 16）和执行顺序。
- 消除重复：此前 `DuplicateSentenceRemoverRule`、`ConstraintDeduplicatorRule`、`OutputFormatDeduplicatorRule`、`InstructionConflictDetectorRule`、`SentenceBudgetRule` 五个类各自内联了逐字相同的 `Pattern.compile("[^.!?]+[.!?]?")` 与配套的 `while (matcher.find()) { trim; if (!isEmpty) add; }` 循环，五份常量与五份循环全部删除，收敛为唯一实现。
- 终止符集合从 ASCII `.!?` 扩展到 `.!?。！？；`，中英混合文本按各自终止符正确切分。这是本版本全部中文能力的来源：五条规则不用各改各的，改一处工具类即同时生效。
- 提供两个入口：`split()` 原样切分（保留边界空白与终止符，满足守恒不变量）；`splitTrimmed()` 切分后削边界空白、丢弃空白句，对应各规则消费句子列表前的通用预处理。另导出两个谓词 `isBoundaryWhitespace(char)` / `isTerminator(char)`，把"什么算边界空白"和"什么算终止符"各自收敛为唯一定义。

接入的 5 条规则及各自的行为变化：
- `DuplicateSentenceRemoverRule`（Level 1）：中文重复句从**完全无法识别**到可以去重。旧正则下整段中文是 1 句，`sentences.size() <= 1` 直接短路返回，规则对中文是彻底的 no-op。
- `ConstraintDeduplicatorRule`（Level 2）：中文约束从**整段 1 句**到正确分句去重。
- `OutputFormatDeduplicatorRule`（Level 2）：中文格式指令从**完全 no-op** 到可去重。
- `InstructionConflictDetectorRule`（Level 2）：冲突判定结果不变，变的是**证据质量**——命中引文从"整段文本"收敛到"精确的那一句"。该规则的 detect-only 性质（`outputText == inputText`、`tokensSaved = 0`）在测试中显式验证未被破坏。
- `SentenceBudgetRule`（Level 2）：中文从**"整段 1 句、永不触发截断"**到真正生效。同时收敛了该类内的第二套 ASCII-only 终止符判定：省略号拼接原本手写 `endsWith(".") || endsWith("?") || endsWith("!")`，与分句正则是两份互不相干的字面量；改走 `SentenceSplitter.isTerminator` 后，中文截断不再拼成「第三句。...」而英文拼成「Third. ...」，同一条规则在两种语言下输出形态一致。

过程中发现并修复的两个回归（本轮最有价值的记录）：
1. **全角终止符被静默丢弃。** 旧写法 `[^.!?]+[.!?]?` 要求"每句至少含一个非终止符"，落单的终止符匹配不上就被丢掉。v1.9.0 把终止符集合扩到全角、却沿用这个写法时，`"真的吗？！"` 的第二个 `！` 就消失了。
   - **归因更正**（这条比结论本身更值得记）：最初判断是"继承了旧正则的既有 quirk"，实测推翻了这个说法——旧 ASCII 正则根本不把 `！` 当终止符，`？！` 落在 `[^.!?]+` 里被完整保留，反而不丢字。也就是说这处数据丢失不是继承来的，是本次改动亲手引入的。归因错了会导致把它当"历史包袱"低优先级处理，实际它是新引入的回归。
   - **修复方式**：确立无损不变量 `String.join("", split(text)).equals(text)`，正则改为两分支 `[^T]+[T]*|[T]+`——任一位置的字符非终止符即匹配前者、是终止符即匹配后者，相邻匹配首尾相接无空隙。契约随之明确变更：连续终止符整体归并到前一句，开头的落单终止符自成一段。
2. **U+3000 全角空格被复制一份。** 同一类"切分不守恒"的第二条路径，方向相反——不是丢失而是重复。
   - **根因**：`String.trim()` 只削 `<= U+0020`，`Character.isWhitespace()` 认 U+3000，两者对"什么是空白"的定义不一致。调用方（各规则的 `preserveBoundaryWhitespace`）按 `Character.isWhitespace` 摘出原文首尾空白、再拼回句子列表前后；`splitTrimmed` 用 `trim()` 削不掉 U+3000，那截空白于是既留在句首、又被调用方补写一遍，`"　今天天气很好。"` 被写成 `"　　今天天气很好。"`。
   - **修复方式**：新增 `isBoundaryWhitespace(char)` 作为唯一定义（取 `Character.isWhitespace`，与调用方同源），`splitTrimmed` 走本类谓词而非依赖 JDK 方法的巧合一致；并为 `splitTrimmed` 确立两条成文契约——**C1 无残留**（返回的每个元素非空、首尾都不是边界空白，防"重复"）、**C2 只削不改**（削掉的必须是边界空白，补回即可逐字符还原原文，防"丢失"）。
   - 附带记录 NBSP（U+00A0）方向相反且不构成 bug：双方都不认它是空白，它始终留在句子内部，既不会被摘出也不会被补写，故一致。

测试：
- 新增 `SentenceSplitterTest`（20 个测试）与 `SentenceBudgetRuleTest`（11 个测试）；总测试数 92 → 123，全绿。
- `SentenceBudgetRule` 此前是零测试覆盖——它是 v1.5.1 就上线的规则，本轮既然动了它的终止符判定，先把测试补齐再改。
- 两处回归修复均做了**变异验证**：临时把实现改回旧写法（`[^T]+[T]?` 的丢字版、`String.trim()` 的重复版），确认对应测试确实变红，再恢复。目的是证明测试真的在守着这两条不变量，而不是碰巧全绿。

零改动范围界定：
- 只新增 `SentenceSplitter.java` 一个 main 文件，另修改 5 个规则类的分句方法（删内联正则、改调工具类）与 `SentenceBudgetRule` 的省略号拼接分支。
- `RuleEngine`、`RuleConfig`、`StepResult`、`ProtectedTextProcessor`、`RuleRegistryConfig` 注册顺序、`DefaultRuleConfigs`、前端 `index.html` / `app.js` / `style.css` 均一行未动；规则总数、Level 归属、规则 ID 与 API 契约完全不变。
- 各规则的 pattern 词表（`FORMAT_PATTERNS` / `CONSTRAINT_PATTERNS` / `INSTRUCTION_PATTERNS`）本轮一个词也没加——本版本只解决"能不能正确分句"，不解决"能不能匹配中文表达"。
- 英文行为回归保护：五条规则的既有英文测试全部保持通过，中文能力是净增量。

状态：
- v1.9.0 完成共享分句层抽取，5 条规则接入，123 个测试全绿。
- 分句是中文支持的必要条件，但不是充分条件：规则的 pattern 词表仍是纯英文，纯中文输入的召回率依然为 0，因此本版本预期不会显著抬升 benchmark 中文压缩率。这是接入 `SentenceSplitter` 之后最大的剩余缺口，已记入待办/风险，下一版主攻。

### ✅ v1.9.1 — ASCII-only 定义泄漏修复：受保护引号 / 就近配对 / 正则层空白统一（2026/8/5）

版本定位：纯正确性修复版本，修复三类"ASCII-only 定义泄漏到中文路径"的缺陷。**benchmark 上的收益与代价均为 0——这是预期结果，不是失败**，原因与证据见下方"归因实验"。

产出：

**改动一：受保护文本的引号判定按"有无歧义"分类**
- 问题：`ProtectedTextProcessor` 的开闭引号判定依赖 `isValidOpeningQuote` / `isValidClosingQuote`，其边界白名单全是 ASCII 标点，隐含假设是"引号旁边不是空白就是英文标点"——这是英文排版习惯。中文不用空格分词，引号天然贴着汉字和全角标点，导致该保护层在中文文本里几乎完全失效。
- 实测失效范围（修复前）：`「」` `『』` `《》` 完全不被识别；`“”` 在闭引号后跟全角逗号、全角句号或汉字时保护失败；ASCII 双引号夹在汉字之间时保护失败。只有闭引号后跟 ASCII 标点或位于字符串结尾时才正常。
- 修法：新增 A 类无歧义引号对（`「」` `『』` `《》` `“”`），开闭符号本身不同，完全跳过边界检查；B 类同形引号（`"` 和 `'`）保留边界启发式，仅将白名单扩展到 CJK 汉字、CJK 标点、全角字符三个区段。
- 例外：`‘’`（U+2018/U+2019）虽开闭不同形，但 `’` 在英文中兼任撇号（don't / isn't），划入 A 类会让 `I said ‘it isn't so’` 在 `isn'` 处提前闭合，故保留在 B 类。

**改动二：A 类采用就近配对**
- 首个配对会让一个漏打的开符号与远处的闭符号配上，中间整段被当作受保护区——一个漏打的符号使后文全部免疫规则，属于静默失效，方向危险。
- 改为：扫描中若再次遇到同一个开符号，将起点重置到新位置，取最近的一对。

**改动三：正则层与谓词层的空白 / 终止符定义统一**
- 问题：v1.9.0 建立了 `isBoundaryWhitespace` / `isTerminator` 两个谓词作为唯一定义，但各规则的正则层仍内联写 `\s` 和 `[.!?]`，两层会分叉。Java 正则的 `\s` 不认全角空格 U+3000，而 `Character.isWhitespace` 认它。
- 修法：`SentenceSplitter` 新增两个公开常量
  - `WHITESPACE = "\p{javaWhitespace}"`（直接映射 `Character.isWhitespace`，与 `isBoundaryWhitespace` 同源）
  - `TERMINATOR_CLASS = "[" + TERMINATORS + "]"`
- 接入 5 处语言无关的归一化点（`ConstraintDeduplicatorRule` / `InstructionConflictDetectorRule` / `OutputFormatDeduplicatorRule` / `SentenceBudgetRule` 的 `splitSentences`，`DuplicateSentenceRemoverRule` 的 `normalizeSentence`）以及 `ChineseFillerRemovalRule` 的全部正则。
- 明确不改：`TokenCounter.wordCount`、`LengthControlRule`、`DuplicatePhraseReducerRule` 的 `split("\\s+")`（一动就连带复杂度阈值与截断预算，patch 版本不碰阈值；且中文无空格，加 U+3000 也救不了这几处，需要分词器，属未来版本）；`NumberNormalizerRule` 的 `\s+`（作用于已匹配的英文数字词组）；三张 pattern 表里约 90 处英文短语的 `\s+`（`be\s+concise` 之类，两个英文单词间不可能出现全角空格）。

测试：
- 总数 123 → 135。新增 12 条，其中 10 条在写完时是红的，实现完成后转绿。
- 流程：先写失败测试把缺陷钉成红色，再改实现，不允许改测试迁就实现。
- 过程记录：Step 1 后 135 个测试 10 红；Step 2（保护层）后 3 红；Step 3（空白 / 终止符）后 0 红。

评测结果：
- 数据集：`real-zh` 由 16 条扩到 20 条（新增 `real-zh-017`~`020`，分别覆盖 `「」` 保留、`“”` 后跟全角标点、`《》` 书名号、全角空格缩进 + 礼貌前缀四个此前失效场景）。

| 分组 | 指标 | v1.9.0 → v1.9.1 |
|------|------|-----------------|
| stress-en | Total tokens saved 27、Avg 38.0%、Median 38.2%、Max 55.6% | 四项逐位不变 |
| real-zh | Total tokens saved | 15 → 25 |
| real-zh | Avg | 3.6% → 4.3% |
| 全量合计 | Total tokens saved / Avg | 42 → 52 token、10.5% → 9.9%（混合数字，仅供记录，不用于解读） |

归因实验（本版最重要的记录）：
- 为确认 real-zh 的提升来自哪里，做了 A/B：保留新数据集不变，将 8 个 `src/main` 文件 `git stash` 退回旧版，`mvnw clean test` 强制全量重编后重跑评测。结果：报告除 Generated 时间戳外**逐字节相同**（Total tokens saved 同为 25，Chinese Filler Removal 同为 6/20）。
- **结论：本次代码修复对 benchmark 的贡献精确为 0。** real-zh 从 15 到 25 的提升全部来自新增的 4 条样本自带的礼貌前缀，与代码改动无关。
- 这个 0 同时说明两件事：改动未破坏任何既有行为（零损失），以及当前数据集测不出本次修复的缺陷（零收益）——20 条真实中文样本中，中文引号保护路径与终止符去重路径一次都未触发。
- 注：首次做该 A/B 时未加 `clean`，Maven 因 `target/` 中残留新代码编译产物而显示 Nothing to compile，两份报告相同是缓存造成的假象，不构成证据；加 `clean` 重跑后结论才成立。此事已修正，记录于此以备后来者参考。

与 v1.9.0 预判的一致性：
- v1.9.0 的 DEVLOG 已预判"规则的 pattern 词表仍是纯英文，纯中文输入的召回率依然为 0，本版本预期不会显著抬升 benchmark 中文压缩率"。v1.9.1 的实测结果与该预判一致。

补记：v1.9.0 的提交遗漏
- `SentenceBudgetRuleTest.java`（11 个测试）在 v1.9.0 提交时被遗漏，一直处于 untracked 状态，未包含在 tag v1.1.6 中。这意味着从 GitHub clone 该 tag 只能跑出 112 个测试，而 DEVLOG 记载为 123——文档与仓库实际不符。本版本将其补入。此条如实记录，不做淡化。

状态：
- v1.9.1 完成三类 ASCII-only 定义泄漏修复，135 个测试全绿。
- benchmark 收益为 0 已被 A/B 实验证实，且该 0 是有信息量的：它同时证明了零损失与"当前数据集测不出本次修复"。
- 下一版主攻方向不变：把各规则的 pattern 词表扩为中英双语。

---

## 后续升级候选池

- Structured Prompt Compressor：未来高级可选规则，面向 structured prompt / prompt template / system prompt / AI-generated prompt；仅评估压缩明显的 section heading、模板套话和装饰性结构，不作为普通自然语言 prompt 的默认规则。
- 设计判断：Structured Prompt Compressor 暂不进入当前 pipeline，因为 BetterPrompt 当前主要处理自然语言 prompt；该方向更适合未来面向结构化 prompt template 的高级可选规则。
- 本地规则语料库扩展（Local Rule Corpus Expansion）：当前很多 rule 依赖固定 patterns；后续优先扩大本地 pattern library / phrase pair library / constraint corpus，而不是依赖外部 API
- Instruction Conflict Detector → Resolver：从检测冲突升级为提供解决建议，但不直接自动改写用户 prompt
- ProtectedTextProcessor 扩展：继续评估 JSON-like blocks / Markdown tables 保护范围
- Optional quote-aware visual diff redesign：未来可重新设计更稳定的最终结果可视化 diff，但当前 Page 3 采用纯文本展示以避免误导
- LengthControl 升级：从 hard truncate 升级到 importance-aware trimming，避免截断核心任务句、debug 错误信息或代码上下文
- TaskAnalyzer 升级：从关键词分类升级到多标签分类和 configurable keyword dictionaries
- Semantic similarity based compression and deduplication：用于更高阶的短语压缩、近似重复句检测和约束去重

本地规则语料库扩展的目标是增加真实用户输入覆盖范围，同时保持核心优化流程低成本、可解释、可测试。未来可以逐步把 patterns / phrase pairs 外部化到 JSON/YAML，例如 `filler_patterns.json`、`semantic_compression_pairs.json`、`constraint_patterns.json`、`conflict_patterns.json`、`format_patterns.json`。

---

## 待完成功能

| 功能 | 优先级 | 说明 |
|------|--------|------|
| CodeBlockProtectorRule 升级 | 中 | 当前 `ProtectedTextProcessor` 已覆盖 fenced code blocks、inline code、quoted text；后续可扩展 JSON-like blocks、Markdown tables |
| Level 3 上下文优化 | 中 | 历史裁剪、摘要记忆、相关性过滤 |
| Level 4 系统级优化 | 低 | 缓存、模型分流、任务拆分 |
| Level 5 高级优化 | 低 | 长期研究方向 |

---

## 决策日志

| 日期 | 决策 | 原因 |
|------|------|------|
| 2026/3/25 | 用 Strategy + Chain of Responsibility | 每条规则独立，新增不影响其他文件 |
| 2026/3/25 | RuleRegistryConfig 集中注册 | 新增规则只改一个文件，零侵入 |
| 2026/3/25 | Token 计数用空格分词 | 快速实现，TokenCounter 隔离，未来替换只改一处 |
| 2026/3/26 | 参数用 LOW/MID/HIGH 而非0-100 | UI 直观，代码自文档化，内部仍映射数字 |
| 2026/3/26 | TaskAnalyzer 用关键词分类而非 ML | 第一版快速实现，架构支持后续替换为 ML 分类器 |
| 2026/3/27 | AI Generate 先占位不实现 | 框架优先，API 接入作为独立迭代 |
| 2026/3/31 | 改为三页 SPA 而非单页 | 内容太多，分页后每页更专注，演示效果更好 |
| 2026/4/4 | 用 Token 效率比替代线性加权公式 | 效率比 = 每个 token 产出的质量，和项目核心目标"提高 token 使用效率"直接对应，有明确经济学含义；加权公式参数主观，无法解释 |
| 2026/4/7 | AI Generate 用 OpenAI 而非 Anthropic | 与 Quality Check 复用同一 API key 和调用方式，零新增依赖；Anthropic API 格式不同，切换需单独适配 |
| 2026/4/15 | NumberNormalizer 实现完整位权解析器而非简单正则 | 简单正则无法处理组合数字（two hundred and fifty），位权算法可正确解析任意合法英文数字词组 |
| 2026/4/20 | 合并 InputCleaner 和 RedundancySuppressor 为 FillerRemoval | 两者本质都是删除社交性填充语，区别仅在位置（开头/结尾），不是强划分维度。合并后用 aggressiveness 参数统一控制，减少职责重合，未来加中间位置的 filler 也无需新规则 |
| 2026/4/25 | 在 FEATURES.md 中以 Scope boundary 段落明确 FillerRemoval / SemanticCompressor / FormatControl 三者的职责边界 | 防止未来新增词条时归属不清。统一判定原则:能直接删除的归 Filler,只能压缩的归 Compressor,改变输出形式的归 FormatControl |
| 2026/4/25 | TokenCounter 选 jtokkit 而非自实现 BPE | jtokkit 是 OpenAI tiktoken 官方词表的 Java 移植，o200k_base 与项目实际调用的 gpt-4o-mini 完全对齐；纯 Java 无 native 依赖，零集成成本；自实现 BPE 需复刻整个词表与合并规则，无价值 |
| 2026/4/27 | 保留 LengthControlRule，并新增 SentenceBudgetRule | SentenceBudgetRule 按句子数量做较自然的结构裁剪；LengthControlRule 继续作为最终 maxWords 硬兜底，两者控制单位不同，不构成功能重叠 |
| 2026/4/30 | 先实现 DuplicateSentenceRemoverRule，而不是 CaseNormalizerRule | 完整重复句删除更直接服务 token optimization，独立性强、风险低、演示效果明显；CaseNormalizerRule 更偏输入规范化，可放到后续版本 |
| 2026/4/30 | CaseNormalizerRule 采用 0.9 大写比例阈值 | 大小写规范化容易误伤专有名词和缩写，因此第一版只处理明显全大写输入，使用更保守的 0.9 阈值降低误改风险 |
| 2026/4/30 | DuplicatePhraseReducerRule 第一版只处理连续重复短语 | 为避免误删用户真实意图，第一版仅处理 exact adjacent duplicate unigram/bigram/trigram，不做语义相似判断；前端 diff 高亮问题后续作为独立 UI 优化处理 |
| 2026/5/1 | 文档版本号体系统一至标准三段式 major.minor.patch | major 留给架构级新维度（Level 3 = v2.0.0，Level 4/5 = v3.0.0）；minor 留给独立新功能模块（Generator / UI 重构 / Quality Check / AI Generate / BPE Tokenizer）；patch 留给单条规则上线。git tag 历史（v1.0.4 / v3.0）保留，文档归文档、tag 归 tag。 |
| 2026/5/3 | Protected Text Safety Layer 采用共享工具类而不是普通 pipeline rule | 共享 `ProtectedTextProcessor` 可以让高风险规则在本地跳过 fenced code blocks 和 inline code。后续保护范围优先评估 quoted text、JSON-like blocks 和 Markdown tables。 |
| 2026/5/8 | RuleEngine 增加 rule-level fault isolation | 单条规则失败不应中断完整优化链路；记录 `status="error"` StepResult 并保持 currentText 不变，可以保留可审计性并让后续规则继续工作。 |
| 2026/7/1 | 先建离线评测 harness 再动规则库 | 在改任何规则之前先量出地基问题：4 条英文样本压缩率 22.1% 而 16 条中文样本压缩率 0.0%，直接暴露"规则库英文中心"这个根因。评测结果同时也是双语改造的施工蓝图——中文压缩率从 0 到多少可以作为每一步改动的可量化验证。若先动规则再补评测，就没有基线可比，也没法证明每一步是否真的把中文压缩率顶起来了。 |
| 2026/7/1 | 中文支持用独立规则类而非改造现有英文规则类 | 保持每条规则的单一职责："英文 filler" 和 "中文 filler" 在词表、句子切分、分词方式上完全不同，塞进同一个类只会让规则变成大杂烩，测试与维护成本非线性上升。独立类还保留了"加规则只改 `RuleRegistryConfig`"的架构约束：新增中文规则不动任何现有 Java 文件、不动任何前端逻辑，风险最低。 |
| 2026/7/8 | 实施验证：v1.8.1 落地时确认继续走"独立中文规则类"路径，不改造英文 `FillerRemovalRule` | 与 2026/7/1 定下的策略一致，落地时再次评估过合并方案，仍然否掉。首版实测表明该路径改动极小：`ChineseFillerRemovalRule.java` 是全新文件，`RuleEngine`、`RuleConfig`、`StepResult` 和任何现有规则（含英文 `FillerRemovalRule`）均一行未动，只加三点同步（见下一条）。这条 v1.8.1 里的"证据式确认"让后续中文规则（Semantic Compressor / Sentence 切分器等）可以放心沿用相同模式。 |
| 2026/7/8 | 新增规则的默认配置必须做"三点同步"：`RuleRegistryConfig` + 前端 `state.rules` + benchmark `DefaultRuleConfigs` | 首跑 benchmark 发现 Chinese Filler Removal `triggeredCount = 0`，一度怀疑规则失效；排查发现只同步了 `RuleRegistryConfig` 和前端 `state.rules`，漏了 `src/test/.../benchmark/DefaultRuleConfigs.frontendDefaults()`。RuleEngine 把配置缺失的规则当 `enabled=false` 直接标 skipped，benchmark 报告因此显示 0.0%。补齐后 3/16 触发、avg 3.6%。以后新增规则一律按"三点同步"清单核对，缺任意一点评测数据都是错的。 |
| 2026/7/8 | v1.8.2 UI 视觉重塑限定为纯 CSS，只改 `style.css`，不动 `index.html`/`app.js`/Java | 视觉层与结构 / 逻辑解耦：所有现有 class 名保持不变，只改样式值，因此零功能风险——不碰 DOM 就不会影响 `app.js` 的选择器与事件绑定，不碰 Java 就不影响任何优化逻辑与 API。单文件改动还意味着可即时回滚（一次 `git revert`/`checkout` 即还原全部视觉），把一次较大范围的重设计压到最低风险等级。canvas 图表配色因硬编码在 `app.js` 内，本次刻意不触碰，避免为了纯视觉对齐而引入逻辑文件的改动风险。 |
| 2026/7/8 | v1.8.3 benchmark 真实数据与合成压力样本必须分组隔离，绝不混合报告 | 混合报告会造成循环论证式的虚高指标：合成压力样本是"故意造来触发规则"的，把它和真实数据合在一起平均，等于用"我构造了能被规则命中的输入"去证明"优化器有效"，是自证。分组后各组只回答自己该回答的问题——真实组（real-zh，3.6%）回答"优化器在真实输入上是否有效"，合成组（stress-en，38.0%）只回答"规则触发行为是否正确"，且在 UI 上强制标注"不代表真实场景表现"。分组是评测可信度的前提：只有把两类样本拆开，3.6% 才是能对外讲的诚实基线，38.0% 才不会被误读成优化器的真实效果。按 `source` 前缀映射分组还预留了将来加入 `real-en` 真实英文组的位置，届时"真实英文"与"合成英文"仍能自然区分。 |
| 2026/8/3 | v1.8.4 定位为纯可信度清理版本，且选择升级 Spring Boot 而非回改文档 | 文档与代码版本不一致、核心新规则零测试覆盖，这类问题在公开仓库里比少一条规则更影响可信度：看仓库的人无法验证"少一条中文规则"意味着什么，却能一眼看出 README 写 3.5 而 `pom.xml` 是 3.2，以及新规则没有测试。选择升级而非改文档，是因为项目已有 83 个测试作为回归保障，升级的验证成本低于长期维护文档不一致的成本，且 3.2 已过 OSS 支持期；实测零代码改动、83 个测试全过。先把已有能力的地基夯实，再继续加中文规则。 |
| 2026/8/4 | 中文分句抽成共享 `SentenceSplitter` utility，而不是在 5 个规则文件里各改各的 | 五处内联正则是逐字相同的 `[^.!?]+[.!?]?`，"各改各的"意味着同一个终止符集合要写五遍、以后每加一种终止符就要再改五处，且五处随时可能改漏一处或改出细微差异——这类沉默的分叉最难查。抽成一处后，扩展终止符集合是单点改动，5 条规则一次性获得中文能力。这也不是新造架构：`ProtectedTextProcessor` 已经确立了"跨规则共享的横切能力做成 utility layer 而非 pipeline rule"的先例（见 2026/5/3），分句与保护区间同属这一类——它们是规则的公共依赖，不是流水线上的一步，不该占一个规则卡片，也不该进 `RuleRegistryConfig`。收益在本轮就兑现了：`SentenceBudgetRule` 里那套跟分句正则毫不相干的第二份终止符字面量（`endsWith(".")/("?")/("!")`），正是因为工具类导出了 `isTerminator` 才被发现并收敛掉。 |
| 2026/8/4 | 保留遗留行为的"正确性"取决于打算把它用在什么地方——扩大适用范围时必须重新论证，不能默认继承 | 旧分句正则要求"每句至少含一个非终止符"，落单终止符会被静默丢弃。在纯英文下这几乎无害（连续 `!!` 罕见），十几个版本没出过问题，因此本能反应是"这是既有 quirk，照搬即可"。但工具适用范围一旦扩到中文，`？！` 是常见组合，同一个行为就从无害 quirk 变成实打实的数据丢失。更值得记的是归因过程：最初以为丢字是继承旧正则来的，实测证明旧 ASCII 正则根本不认全角终止符、反而把 `？！` 完整保留——这处丢失是本次扩展终止符集合时亲手引入的回归。归因错了会把新回归当历史包袱低优先级处理。教训有两条：一是"旧代码一直没出问题"只证明它在旧输入范围内没出问题，扩大范围等于换了一批输入，全部隐含前提都要重新验；二是遇到"这是老问题吧"的直觉，先跑一遍旧实现做对照，别靠推断定性。修复方式也据此升级为可机检的形式——用 `join("", split(text)).equals(text)` 这样的不变量把"不许丢字"写成断言，而不是靠人工逐个 case 检查。 |
| 2026/8/5 | 引号定界符按"开闭符号是否同形"分为 A/B 两类，而非"给中文加分支" | 分类依据是符号本身有无歧义，与语言无关。`「」` `『』` `《》` `“”` 的开闭符号本身不同，一个字符出现在哪里就已经确定了它是开还是闭，边界检查对它们毫无信息量、只会误杀；`"` 和 `'` 同形，不看上下文无法判断开闭，边界启发式对它们仍是必需的。按语言加分支则会让判定逻辑随语言数量线性膨胀，且每加一种语言都要重新想一遍边界白名单。`‘’` 因 `’` 在英文中兼任撇号（don't / isn't）作为例外留在 B 类——划入 A 类会让 `I said ‘it isn't so’` 在 `isn'` 处提前闭合。 |
| 2026/8/5 | A 类采用就近配对而非首个配对 | 首个配对会让漏打的开符号使后文整段免疫规则，是静默失效：用户少打一个引号，后面所有内容都不再被优化，而界面上不会有任何提示。就近配对最坏情况只是保护范围偏小（该保护的没保护到），用户能从输出里看出来。宁可保护得少，不可静默地保护得多。 |
| 2026/8/5 | 正则层空白定义统一为 `\p{javaWhitespace}` 而非 `[\s　]` | 前者直接映射 `Character.isWhitespace`，与谓词层 `isBoundaryWhitespace` 是同一定义的两种写法，不是碰巧一致；后者只是"把已知的那个缺口手工补上"，两层定义仍然各写各的，随时可能再次分叉。v1.9.0 的"唯一定义"原则至此从谓词层覆盖到正则层。 |
---

## 风险与阻塞

| 日期 | 类型 | 描述 | 状态 |
|------|------|------|------|
| 2026/3/25 | 阻塞 | Claude Code 生成文件路径不在 IntelliJ 项目目录 | ✅ 已解决：在项目目录内启动 Claude Code |
| 2026/3/31 | 阻塞 | style.css 写入失败（文件被 IntelliJ 锁定） | ✅ 已解决：停止项目运行后重试 |
| 2026/3/31 | 风险 | Token 计数用空格分词，与真实 BPE 有偏差 | ✅ 已解决：v1.5.0 接入 jtokkit (o200k_base) |
| 2026/8/3 | 风险 | `ProtectedTextProcessor` 对中文全角引号存在盲区：`isValidClosingQuote` 要求闭引号后为空白 / 字符串结尾 / ASCII 标点，因此中文里常见的 "谢谢"这个词（闭引号后跟汉字）和 "谢谢"。（闭引号后跟全角句号）都不会被识别为受保护区间。对 `ChineseFillerRemovalRule` 恰好无害（引号字符不在 `BOUNDARY_CLASS` 里，删除模式结构上够不到引号内容），但对后续中文规则（如中文 Semantic Compressor 做词表替换时）可能是真问题 | ✅ 已解决（v1.9.1）：引号判定按开闭符号是否同形分 A/B 两类，A 类（`「」` `『』` `《》` `“”`）完全跳过边界检查，B 类（`"` `'`）的边界白名单扩展到 CJK 汉字 / CJK 标点 / 全角字符 |
| 2026/8/4 | 风险 | 各规则的 `FORMAT_PATTERNS` / `CONSTRAINT_PATTERNS` / `INSTRUCTION_PATTERNS` 全是英文词表。v1.9.0 让 5 条规则能正确切分中文句子，但切出来的中文句子仍匹配不上任何 pattern，纯中文输入的召回率依然为 0。分句是必要条件不是充分条件——这是接入 `SentenceSplitter` 之后最大的剩余缺口 | ⚠ 待处理（本轮未做，下一版主攻方向） |
| 2026/8/4 | 风险 | 各规则 `splitSentences` 里的 `replaceAll("\\s+", " ")`，其 `\s` 不认全角空格 U+3000，与 `SentenceSplitter.isBoundaryWhitespace`（`Character.isWhitespace`，认 U+3000）的边界空白定义不同源。v1.9.0 刚在 `splitTrimmed` 上因为同一类"空白定义不一致"踩了 U+3000 被复制的坑，这里是同一个雷的另一处未清理版本 | ◐ 部分解决（v1.9.1）：`SentenceSplitter` 导出 `WHITESPACE = "\p{javaWhitespace}"`（与 `isBoundaryWhitespace` 同源）并接入 5 处语言无关归一化点 + `ChineseFillerRemovalRule` 全部正则。`TokenCounter.wordCount` / `LengthControlRule` / `DuplicatePhraseReducerRule` 的 `split("\\s+")` 明确未改：一动就连带复杂度阈值与截断预算，patch 版本不碰阈值；且中文无空格，加 U+3000 也救不了这几处，需要分词器，属未来版本 |
| 2026/8/5 | 风险 | A 类引号扫描器是线性的、不认嵌套。`「外「内」外」` 会按就近配对保护 `「内」`，剩余的 `「外` 与 `外」` 不成对 | ⚠ 已知行为（本轮未处理）：当前测试通过，但这是隐含行为，记录在此 |
| 2026/8/5 | 风险 | 中文句子之间仍用半角空格拼接（`String.join(" ", ...)`），`解释一下递归。 ` 结尾会多一个空格。中文本不该用空格连接句子 | ⚠ 待处理（本轮未改）：改动会牵动一批现有测试的期望值 |
| 2026/8/5 | 风险 | 当前 benchmark 数据集无法验证中文引号保护与中文终止符去重——20 条样本中这两条路径触发次数均为 0 | ⚠ 待处理：需要更有针对性的样本，或等 v1.10.0 的中文 pattern 表落地后一并评估 |
| 2026/8/5 | 风险 | Mockito self-attaching 警告（JDK 21 起动态挂载 agent 需显式声明）与 `QualityComparisonControllerTest` 的 unchecked cast 警告 | ⚠ 已知技术债（本版未处理） |

---

## 注释规范

从 v1.0.0 起，所有 Java 文件必须包含以下注释：

### 类级注释模板

```java
/**
 * [类名] — [一句话说明这个类做什么]
 *
 * 当前实现：[现在的算法逻辑]
 * 未来升级方向：[后续可以怎么改进]
 */
```

### 方法级注释模板

```java
/**
 * [方法作用]
 *
 * @param [参数名] [参数说明]
 * @return [返回值说明]
 */
```

### Mock 标注规范

所有 Mock 实现必须在方法内注明：

```java
// TODO: 当前为 Mock 实现，真实算法应该：
// 1. [升级方向1]
// 2. [升级方向2]
```

---

## 下一步行动

1. 中文版 Filler Removal 已在 v1.8.1 完成（中文样本平均压缩率 0.0% → 3.6%）；中文 Sentence 切分器已在 v1.9.0 完成（共享 `SentenceSplitter`，5 条规则接入）。
2. 把各规则的 `FORMAT_PATTERNS` / `CONSTRAINT_PATTERNS` / `INSTRUCTION_PATTERNS` 扩为中英双语——这是分句打通之后最大的剩余缺口，纯中文输入当前召回率仍为 0。
3. `ProtectedTextProcessor` 的中文引号盲区与正则层空白定义分叉已在 v1.9.1 修复（A/B 类引号判定 + `SentenceSplitter.WHITESPACE`）；剩余的 `split("\\s+")` 三处（`wordCount` / `LengthControl` / `DuplicatePhraseReducer`）需要分词器，留到未来版本。
4. 扩大 benchmark 中文样本集：当前 20 条真实中文样本对中文引号保护与中文终止符去重的触发次数均为 0，本次修复在数据集上完全测不出来，需要更有针对性的样本。
5. 继续评估中文版 Semantic Compressor、Structured Prompt Compressor、本地规则语料库扩展、Instruction Conflict Resolver 升级、JSON-like blocks / Markdown tables 保护等方向。

---

*维护人：Andy*
