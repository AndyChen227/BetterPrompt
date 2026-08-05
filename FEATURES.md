# BetterPrompt 功能清单 v1.9.1

> 本文档根据实际代码生成，记录项目每个功能的实现状态、细节和验证方式。
> 更新规则：每完成或修改一个功能，同步更新对应条目。

---

## 功能完成度总览

| 模块 | 功能数 | ✅ 已完成 | 🔧 有已知局限 | ❌ 未实现 |
|------|--------|-----------|--------------|----------|
| 后端核心框架 | 4 | 3 | 1 | 0 |
| Level 1 优化规则 | 10 | 8 | 2 | 0 |
| Level 2 优化规则 | 6 | 3 | 3 | 0 |
| Prompt Generator | 2 | 2 | 0 | 0 |
| REST API | 4 | 4 | 0 | 0 |
| 前端 UI | 5 | 5 | 0 | 0 |
| 质量对比（Quality Check） | 6 | 6 | 0 | 0 |
| 评测能力（Benchmark） | 2 | 2 | 0 | 0 |
| **合计** | **39** | **32** | **7** | **0** |

当前规则架构 16 rules（v1.8.1 新增 Chinese Filler Removal）。前端默认启用 14/16 rules；`SentenceBudgetRule` 和 `LengthControlRule` 已实现但默认关闭，避免普通优化流程意外 hard truncation，用户可手动启用。

v1.7.0 是 backend architecture / stability 更新，不新增用户侧页面或规则。OpenAI Chat Completions 调用已统一到 `OpenAiChatClient`，`AiPromptGenerator` 和 `QualityComparisonController` 共享该 service；request JSON 使用 Jackson `ObjectMapper` 构造，response JSON 使用 Jackson `JsonNode` 解析。

v1.8.0 新增离线评测能力和只读 Page 5 Benchmark。评测 harness 通过 `@SpringBootTest + @Tag("benchmark")` autowire 真实 `RuleEngine`，把优化器当黑盒批量跑 `benchmark/dataset/prompts.json`，产出 `benchmark-results.json` 与 `benchmark-report.md`。Page 5 只读展示 overall / byRule / perPrompt 三层结果，负压缩率标红。本版本零侵入：未改动任何 rule / engine / optimizer / model 代码，只新增 test 代码与前端 static 文件。评测同时暴露了现有规则库对真实中文 prompt 无效的问题（详见"十一、Benchmark 评测能力与关键发现"）。

v1.8.1 新增第一条中文规则 `ChineseFillerRemovalRule`（Level 1），独立于英文 `FillerRemovalRule`，未改造任何现有英文规则类。规则入口做语言门控（检测 `一-鿿` 汉字），纯英文输入自动 no-op，不干扰英文链路；含中文时按 aggressiveness 三档累积清理独立客套 / 句首礼貌前缀 / 礼貌包裹壳，并设"绝对不删清单"避开含语义/指令意图的表达。共享 `ProtectedTextProcessor` 保护 code / inline code / quoted text。benchmark 16 条真实中文 prompt 平均压缩率从 v1.8.0 的 **0.0% 提升到 3.6%**（3/16 触发，触发时平均省 5 token，单条最高 32.1%）。详见"2.2 ChineseFillerRemovalRule"与"十一、Benchmark 评测能力与关键发现"。

v1.8.3 将评测体系升级为"按语言分组"。数据集扩展为 16 条 `real-zh` 真实中文 prompt + 4 条 `stress-en` 英文合成压力样本，按 `source` 语言后缀映射分组（`real-zh → zh`、`stress-en → en`，预留将来的 `real-en`）；`BenchmarkHarness` 输出升级为 `groups` 结构（每组独立 overall / byRule / perPrompt），全量合计单独放 `totalOverall`，`benchmark-report.md` 同步分组；Page 5 升级为分组展示，每组独立统计卡 / 规则贡献图 / 可折叠明细表，英文合成组强制标注"合成样本，用于验证规则触发，不代表真实场景表现"，明细表默认按压缩率降序、零变化行弱化、负值标红、默认折叠，并兼容旧版非分组 JSON 降级为单组渲染。方法论上真实数据与合成压力样本严格分开统计、展示、解读——真实组回答"优化器在真实输入上是否有效"，合成组只回答"规则触发行为是否正确"，两组数字绝不混合。本次未改动任何 rule / engine / model / `DefaultRuleConfigs` 规则配置。详见"十一、Benchmark 评测能力与关键发现"的 11.7 章节。

v1.9.1 是纯正确性修复版本，修复三类"ASCII-only 定义泄漏到中文路径"的缺陷，不新增用户侧规则或页面：

1. **受保护文本的引号判定按"有无歧义"分类。** `ProtectedTextProcessor` 的 `isValidOpeningQuote` / `isValidClosingQuote` 边界白名单原本全是 ASCII 标点，隐含假设"引号旁边不是空白就是英文标点"——这是英文排版习惯，中文不用空格分词、引号天然贴着汉字和全角标点，导致该保护层在中文文本里几乎完全失效。实测失效范围（修复前）：`「」` `『』` `《》` 完全不被识别；`“”` 在闭引号后跟全角逗号、全角句号或汉字时保护失败；ASCII 双引号夹在汉字之间时保护失败；只有闭引号后跟 ASCII 标点或位于字符串结尾时才正常。修复方式是分 A/B 两类——A 类无歧义引号对（`「」` `『』` `《》` `“”`）开闭符号本身不同，完全跳过边界检查；B 类同形引号（`"` `'`）保留边界启发式，仅将白名单扩展到 CJK 汉字、CJK 标点、全角字符三个区段。`‘’` 是刻意的例外：虽开闭不同形，但 `’` 在英文中兼任撇号（don't / isn't），划入 A 类会让 `I said ‘it isn't so’` 在 `isn'` 处提前闭合，故留在 B 类。详见 1.5 节。
2. **A 类采用就近配对。** 首个配对会让一个漏打的开符号与远处的闭符号配上，中间整段被当作受保护区——一个漏打的符号使后文全部免疫规则，属于静默失效。改为扫描中若再次遇到同一个开符号则把起点重置到新位置，取最近的一对。
3. **正则层与谓词层的空白 / 终止符定义统一。** v1.9.0 建立了 `isBoundaryWhitespace` / `isTerminator` 两个谓词作为唯一定义，但各规则的正则层仍内联写 `\s` 和 `[.!?]`，两层会分叉——Java 正则的 `\s` 不认全角空格 U+3000，而 `Character.isWhitespace` 认它。`SentenceSplitter` 因此新增两个公开常量 `WHITESPACE = "\p{javaWhitespace}"`（直接映射 `Character.isWhitespace`，与 `isBoundaryWhitespace` 同源）与 `TERMINATOR_CLASS = "[" + TERMINATORS + "]"`，接入 5 处语言无关的归一化点（`ConstraintDeduplicatorRule` / `InstructionConflictDetectorRule` / `OutputFormatDeduplicatorRule` / `SentenceBudgetRule` 的 `splitSentences`，`DuplicateSentenceRemoverRule` 的 `normalizeSentence`）以及 `ChineseFillerRemovalRule` 的全部正则。明确不改的部分：`TokenCounter.wordCount`、`LengthControlRule`、`DuplicatePhraseReducerRule` 的 `split("\\s+")`（一动就连带复杂度阈值与截断预算，patch 版本不碰阈值；且中文无空格，加 U+3000 也救不了这几处，需要分词器）；`NumberNormalizerRule` 的 `\s+`（作用于已匹配的英文数字词组）；三张 pattern 表里约 90 处英文短语的 `\s+`（`be\s+concise` 之类，两个英文单词间不可能出现全角空格）。

测试总数 123 → 135，新增 12 条中有 10 条在写完时是红的，实现完成后转绿（流程是先写失败测试把缺陷钉成红色，再改实现，不允许改测试迁就实现）。评测方面 `real-zh` 由 16 条扩到 20 条，Total tokens saved 15 → 25、Avg 3.6% → 4.3%，`stress-en` 四项（27 token / 38.0% / 38.2% / 55.6%）逐位不变；但经 A/B 实验（退回 8 个 `src/main` 文件 + `mvnw clean test` 强制全量重编）证实，**本次代码修复对 benchmark 的贡献精确为 0**，提升全部来自新增 4 条样本自带的礼貌前缀。该结论与 v1.9.0 的预判一致。另：`SentenceBudgetRuleTest.java`（11 个测试）在 v1.9.0 提交时被遗漏、未包含在 tag v1.1.6 中，本版本补入。

> 文档同步缺口（如实记录）：本文档的分章节内容（一～十一章）目前同步到 v1.8.3，v1.8.4 与 v1.9.0 的变更未回填，因此正文中查不到 `SentenceSplitter` 相关章节；v1.9.1 只更新了本摘要与 1.5 节。完整的 v1.9.0 记录见 `DEVLOG.md` 里程碑与 `README.md` 的 Architecture / Roadmap 章节。

---

## 一、后端核心框架

### 1.1 Rule 接口（Strategy 模式）
✅ 已完成并测试

**接口方法列表**（`Rule.java`）：
| 方法 | 返回类型 | 说明 |
|------|----------|------|
| `getRuleId()` | `String` | 唯一 camelCase ID，与请求 JSON 中的键对应（如 `"fillerRemoval"`） |
| `getRuleName()` | `String` | 人类可读的展示名（如 `"Input Cleaner"`） |
| `getRuleLevel()` | `String` | 分组标签（如 `"Level 1"` 或 `"Level 2"`） |
| `getDescription()` | `String` | 前端 UI 展示的简短描述 |
| `apply(String inputText, RuleConfig config)` | `StepResult` | 执行规则变换，inputText 为 null 时视为空字符串 |

**设计约束**（来自代码注释）：
- `apply()` 绝不能抛出 checked exception，错误须封装在 `StepResult` 中（status="error"）
- `apply()` 必须始终返回非空的 `StepResult`
- 每条 Rule 完全自包含，所有算法逻辑仅在 Rule 类内部实现
- RuleEngine 仅依赖 Rule 接口，不感知具体实现

**验证方式**：实现任意 Rule → 注册到 RuleRegistryConfig → 启动应用 → POST /api/optimize → 检查 steps 中包含对应 ruleName

---

### 1.2 RuleEngine（流水线执行器）
✅ 已完成并测试

**执行逻辑**（`RuleEngine.java`，`optimize()` 方法）：

1. 取 `request.getPrompt()`，null 时转为空字符串
2. 对原始文本调用 `TokenCounter.count()` 记录 `originalTokens`
3. 按 `RuleRegistryConfig` 注入的列表顺序遍历每条 Rule：
   - 若该 Rule 的 `RuleConfig` 为 null，或 `config.isEnabled() == false` → 构建"skipped" StepResult（inputText=outputText=currentText，tokensSaved=0，changes=`["[SKIPPED] Rule is disabled"]`），`currentText` 不变
   - 否则 → 调用 `rule.apply(currentText, config)`；若返回的 StepResult status 为空或 blank，RuleEngine 才设置为 `"done"`，不会覆盖 rule-provided status；随后用 `step.getOutputText()` 更新 `currentText`（若 outputText 为 null 则 currentText 不变）
   - 若单条 Rule 抛出异常 → RuleEngine 构建 `status="error"` 的 StepResult，inputText/outputText 均保持为当前 `currentText`，tokensSaved=0，记录错误 changes，后续 Rule 继续执行
4. 对最终 `currentText` 调用 `TokenCounter.count()` 得 `finalTokens`
5. 计算压缩率：`Math.round((1.0 - finalTokens / originalTokens) * 1000.0) / 10.0`（保留一位小数），originalTokens=0 时压缩率为 0.0
6. 构建 `OptimizationResult`（steps 列表、finalPrompt、tokenStats）并返回

**byRule 贡献度 Map**：key 为 `rule.getRuleName()`，value 为 `Math.max(0, step.getTokensSaved())`（负值（TaskAnalyzer 追加 tag 时）记为 0）

**验证方式**：POST /api/optimize，传入包含多条规则的请求；检查响应中 steps 数组长度等于注册规则数（15），跳过的 rules status="skipped"，执行的 rules status="done" 或 rule-provided status，单条规则失败时返回 status="error" 且 pipeline 不会中断。v1.6.2 新增 `RuleEngineTest` 覆盖 status preservation。

### 1.2.1 RuleConfig（规则参数配置）
✅ 已完成并测试

**参数读取能力**：
- `isEnabled()`：判断 Rule 是否启用
- `getIntParam(String key, int defaultValue)`：读取整数参数
- `getDoubleParam(String key, double defaultValue)`：读取浮点参数
- `getBooleanParam(String key, boolean defaultValue)`：读取布尔参数，供 `DuplicateSentenceRemoverRule`、`DuplicatePhraseReducerRule` 等规则复用统一逻辑
- `getStringParam(String key, String defaultValue)`：读取字符串参数

v1.6.2 起，`RuleConfig` 统一支持 int / double / boolean / string 参数读取；`CaseNormalizerRule` 已改为通过 `getDoubleParam(...)` 读取 `uppercaseRatioThreshold`，不再保留规则内部重复的 double parsing helper。

---

### 1.3 RuleRegistryConfig（规则注册表）
✅ 已完成并测试

**当前注册的规则列表及执行顺序**（`RuleRegistryConfig.java`）：

| 执行顺序 | 类名 | ruleId | 所属 Level |
|---------|------|--------|-----------|
| 1 | `FillerRemovalRule` | `fillerRemoval` | Level 1 |
| 2 | `ChineseFillerRemovalRule` | `chineseFillerRemoval` | Level 1 |
| 3 | `CaseNormalizerRule` | `caseNormalizer` | Level 1 |
| 4 | `TaskAnalyzerRule` | `taskAnalyzer` | Level 1 |
| 5 | `SemanticCompressorRule` | `semanticCompressor` | Level 1 |
| 6 | `StructureMinimizerRule` | `structureMinimizer` | Level 1 |
| 7 | `DuplicateSentenceRemoverRule` | `duplicateSentenceRemover` | Level 1 |
| 8 | `DuplicatePhraseReducerRule` | `duplicatePhraseReducer` | Level 1 |
| 9 | `PunctuationNormalizerRule` | `punctuationNormalizer` | Level 1 |
| 10 | `NumberNormalizerRule` | `numberNormalizer` | Level 1 |
| 11 | `OutputFormatDeduplicatorRule` | `outputFormatDeduplicator` | Level 2 |
| 12 | `ConstraintDeduplicatorRule` | `constraintDeduplicator` | Level 2 |
| 13 | `InstructionConflictDetectorRule` | `instructionConflictDetector` | Level 2 |
| 14 | `SentenceBudgetRule` | `sentenceBudget` | Level 2 |
| 15 | `LengthControlRule` | `lengthControl` | Level 2 |
| 16 | `FormatControlRule` | `formatControl` | Level 2 |

**新增规则的步骤**：
1. 创建 `YourNewRule.java`，实现 `Rule` 接口（放在 `optimizer/` 下任意子包）
2. 在 `RuleRegistryConfig.rules()` 的 `List.of(...)` 中添加 `new YourNewRule()` 到期望的位置
3. 完成。不需要修改其他任何文件

**删除规则**：从 `List.of(...)` 中删除对应条目即可

---

### 1.3.1 OpenAI 调用统一层（OpenAI Client Refactor）
✅ 已完成并测试（v1.7.0）

`OpenAiChatClient` 是统一的 OpenAI Chat Completions backend service。它负责 API key 校验、request JSON 构造、HTTP 调用、response JSON 解析和非 200 错误处理。

**接入方**：
- `AiPromptGenerator` 通过构造函数注入 `OpenAiChatClient`，不再直接维护 `HttpClient`、request body builder 或 response parser。
- `QualityComparisonController` 通过构造函数注入 `OpenAiChatClient`，不再直接维护 `callChat` / `buildRequestBody` / `extractContent` / JSON escape helper。

**JSON 处理**：
- request JSON 使用 `ObjectMapper.writeValueAsString(...)` 构造。
- response JSON 使用 `objectMapper.readTree(...)` / `JsonNode` 解析 `choices[0].message.content`。
- 不再使用手写 JSON string 或 `indexOf` 手动解析 OpenAI response content。

**配置项**：
- `openai.api.key=${OPENAI_API_KEY:}`
- `openai.api.url=https://api.openai.com/v1/chat/completions`
- `openai.model=gpt-4o-mini`

`OpenAiChatClient` 不是用户侧新功能，而是 backend architecture / maintainability improvement。它让 AI Prompt Generator 和 Quality Check 共享同一套 OpenAI 调用路径，降低重复代码和 JSON 解析风险。

---

### 1.4 TokenCounter

**实现状态：✅ 已实现（v1.5.0 接入真实 BPE）**

**算法说明：**

接入 [jtokkit 1.1.0](https://github.com/knuddels/jtokkit)（OpenAI tiktoken
的 Java 移植版），采用 `o200k_base` 编码器，与项目实际调用的 gpt-4o-mini
（QualityComparisonController 与 AiPromptGenerator）完全对齐。

实现要点：
1. 应用启动时通过静态初始化块加载 `Encoding` 单例，BPE 词表只构建一次（约 100-200ms）
2. `Encoding` 实例线程安全，所有 `count()` 调用零额外开销
3. `count(String)` 方法签名与 v1.4.x 完全一致，所有调用方无需修改
4. 新增 `wordCount(String)` 提供按空白分词的词数语义，供"逻辑判断"场景使用
5. 新增 `getEncodingName()` 返回当前编码器名，便于调试

**API：**
- `static int count(String text)` — 真实 BPE token 数
- `static int wordCount(String text)` — 按空白分词的词数
- `static String getEncodingName()` — 返回 `"O200K_BASE"`

**Scope boundary**:
- 本类只负责 token / 词数的"计数"，不修改任何文本内容
- "BPE token 数" 用于前端显示与 Quality Check 的效率比计算
- "词数" 用于规则内部的逻辑判断（复杂度阈值、长度 budget）
- 两种语义并存且不互相污染

**示例：**

| 输入 | `wordCount()` | `count()` (BPE) | 差异原因 |
|------|---------------|-----------------|---------|
| `Hello world!` | 2 | 3 | `!` 被单独切为独立 token |
| `Write a function to sort an array.` | 7 | 8 | `.` 被单独切为独立 token |

**未来升级方向：**
- 若项目后续切换到 Claude (Anthropic)，将 `ENCODING_TYPE` 改为对应编码即可
- 增加 batch 接口，一次 encode 多段文本以减少调用开销
- 支持多模型 token 数对比（同时返回 GPT-4o 和 GPT-3.5 的估算）

---

### 1.5 Protected Text Safety Layer
✅ 部分完成（v1.5.7）

**实现位置：**
- `src/main/java/com/betterprompt/betterpromptbyandyy2/optimizer/util/ProtectedTextProcessor.java`

**v1.6.2 API 命名清晰化**
- 新 public API：`transformOutsideProtectedText(String text, UnaryOperator<String> transformer)`。
- 旧方法 `transformOutsideMarkdownCode(...)` 保留为 backward-compatible wrapper，避免破坏历史调用。
- 主要 Rule caller 已更新为使用更准确的新方法名。
- protected text safety layer 的保护范围仍是 Markdown fenced code blocks、inline code、quoted text。

**v1.6.0 更新：Quoted Text Protection**
- `ProtectedTextProcessor` 现在保护 Markdown fenced code blocks、Markdown inline code 和 quoted text。
- quoted text 范围包括 double-quoted text、single-quoted text、curly double quotes、curly single quotes。
- 这是安全层能力升级，不是独立 rule，不新增前端 rule card，也不改变 `RuleRegistryConfig`。
- 所有已经接入 `ProtectedTextProcessor` 的 rule 自动受益。
- 引号内文本保持 byte-for-byte unchanged，引号外文本仍可正常优化。
- 支持简单 escaped quote；避免把 `Don't` 这类 apostrophe 误判为 single quote。
- 未闭合 quote 不保护，避免误吞后续正文。
- 当前接入规则包括 `CaseNormalizerRule`、`StructureMinimizerRule`、`DuplicateSentenceRemoverRule`、`DuplicatePhraseReducerRule`、`PunctuationNormalizerRule`、`NumberNormalizerRule`、`SemanticCompressorRule`、`OutputFormatDeduplicatorRule`、`ConstraintDeduplicatorRule`、`InstructionConflictDetectorRule`、`FormatControlRule`。
- JSON-like blocks、Markdown tables 和 custom delimiters 仍属于未来 protected text 扩展范围。

**v1.9.1 更新：引号判定按"开闭符号是否同形"分 A/B 两类**
- 分类依据是符号本身有无歧义，与语言无关，不是"给中文加一个分支"。

| 类别 | 引号对 | 边界检查 |
|------|--------|----------|
| A 类：无歧义引号对 | `「」` `『』` `《》` `“”` | 完全跳过。开闭符号本身不同，一个字符出现在哪里就已确定它是开还是闭，边界检查对它们毫无信息量、只会误杀 |
| B 类：同形引号 | `"` `'` `‘’` | 保留边界启发式，白名单扩展到 CJK 汉字、CJK 标点、全角字符三个区段 |

- `‘’` 是刻意留在 B 类的例外：`’` 在英文中兼任撇号（don't / isn't），划入 A 类会让 `I said ‘it isn't so’` 在 `isn'` 处提前闭合。
- A 类采用**就近配对**：扫描中若再次遇到同一个开符号，把起点重置到新位置，取最近的一对。首个配对会让一个漏打的开符号与远处的闭符号配上，中间整段被当作受保护区，使后文全部免疫规则——这是静默失效，界面上没有任何提示；就近配对最坏只是保护范围偏小，用户能从输出里看出来。宁可保护得少，不可静默地保护得多。
- 修复前的实测失效范围：`「」` `『』` `《》` 完全不被识别；`“”` 在闭引号后跟全角逗号、全角句号或汉字时保护失败；ASCII 双引号夹在汉字之间时保护失败。只有闭引号后跟 ASCII 标点或位于字符串结尾时才正常。

**当前保护范围：**
- Markdown fenced code blocks（triple backticks）
- inline code（single backticks）
- double-quoted text
- single-quoted text
- curly double quotes
- curly single quotes
- CJK quotation marks：`「」` `『』` `《》`（v1.9.1 新增）

**当前接入规则：**
- `CaseNormalizerRule`
- `FillerRemovalRule`
- `ChineseFillerRemovalRule`
- `StructureMinimizerRule`
- `DuplicateSentenceRemoverRule`
- `DuplicatePhraseReducerRule`
- `PunctuationNormalizerRule`
- `NumberNormalizerRule`
- `SemanticCompressorRule`
- `FormatControlRule`
- `ConstraintDeduplicatorRule`
- `InstructionConflictDetectorRule`

**行为说明：**
- 上述高风险文本转换规则只处理 protected regions 之外的普通自然语言文本；`FormatControlRule`、`ConstraintDeduplicatorRule` 和 `InstructionConflictDetectorRule` 也已接入该保护层。`ConstraintDeduplicatorRule` 只处理 protected regions 外部文本，`InstructionConflictDetectorRule` 只检测 protected regions 外部文本，不会被 code block / inline code 中的指令触发
- fenced code blocks 和 inline code 会保持 byte-for-byte unchanged
- protected regions 之外的普通文本仍然可以被正常优化
- 该能力是共享 utility layer，不是单独的前端规则卡片，也不是独立 pipeline rule

**已知边界：**
- 已保护 quoted text（含 v1.9.1 起的中文引号 `「」` `『』` `《》`）
- A 类引号扫描器是线性的、**不认嵌套**：`「外「内」外」` 会按就近配对保护 `「内」`，剩余的 `「外` 与 `外」` 不成对。当前测试通过，但这是隐含行为，如实记录
- 当前 benchmark 数据集无法验证中文引号保护：20 条真实中文样本中该路径触发次数为 0
- 不保护未包在 fenced code block 中的 JSON-like blocks
- 不保护 Markdown tables
- 不支持 arbitrary custom delimiters

**未来扩展：**
- JSON block / Markdown table protection
- budget-aware protection

**验证说明：**
- `ProtectedTextProcessorTest`
- `TaskAnalyzerRuleTest`
- `RuleEngineTest`
- `ProtectedMarkdownPipelineTest`
- `CaseNormalizerRuleTest`
- `StructureMinimizerRuleTest`
- `DuplicateSentenceRemoverRuleTest`
- `DuplicatePhraseReducerRuleTest`
- `PunctuationNormalizerRuleTest`
- `NumberNormalizerRuleTest`
- `SemanticCompressorRuleTest`
- `FormatControlRuleTest`
- v1.6.2 focused regression tests passed（TaskAnalyzer WRITING classification、CaseNormalizer double param、RuleEngine status preservation、protected text API）
- Focused protected Markdown regression suite passes
- `mvn -DskipTests compile` passes
- 当前 v1.7.0 验证不声称标准 `mvn -q test` 可在当前 shell 直接运行；详见文末 v1.7.0 验证说明
- `git diff --check` passes

---

## 二、Level 1 优化规则

### 2.1 FillerRemovalRule

Protected text: `FillerRemovalRule` now uses `ProtectedTextProcessor`, so Markdown fenced code blocks, inline code, and quoted text are preserved while social filler outside protected regions can still be removed.

示例：`Please explain why "thanks in advance" sounds polite. Thanks in advance.` → `Please explain why "thanks in advance" sounds polite.`
✅ 已完成并测试（代码注释标注为"real algorithm"）

合并自原 InputCleanerRule（开头清理）和 RedundancySuppressorRule（结尾清理），统一由 `aggressiveness` 参数控制。

**参数**：`aggressiveness`（int，0–100，默认 50）

**三档行为差异**（`FillerRemovalRule.java`）：

**LOW（0–30）** — 开头 + 3 个最常见结尾套话：

开头（4 个正则，均匹配行首，`CASE_INSENSITIVE`）：
```
^\s*good\s+(morning|afternoon|evening)[,!.\s]+
^\s*hello[,!.\s]+
^\s*hi[,!.\s]+
^\s*hey[,!.\s]+
```

结尾套话（`\b` 前缀，`CASE_INSENSITIVE`）：
```
\bI hope this helps[.!]*
\bthanks in advance[.!]*
\bthank you for your time[.!]*
```

**MEDIUM（31–70）** — LOW + 礼貌性请求开头 + 5 个结尾套话：

开头（9 个正则，更具体的在前以防部分匹配，`CASE_INSENSITIVE`）：
```
^\s*i was hoping you could\s+
^\s*i need you to\s+
^\s*would you please\s+
^\s*could you please\s+
^\s*can you please\s+
^\s*could you\s+
^\s*can you\s+
^\s*would you\s+
^\s*please\s+
```

结尾套话（新增 5 条）：
```
\bplease let me know[^.]*[.!]*
\bfeel free to ask[^.]*[.!]*
\bdon'?t hesitate to (ask|contact)[^.]*[.!]*
\blet me know if you have any (questions|concerns|issues)[^.]*[.!]*
\bif you have any (questions|concerns|issues)[^.]*[.!]*
```

**HIGH（71–100）** — MEDIUM + 软性开头 + 中间 filler 词 + 4 个结尾套话：

软性开头正则（行首，`CASE_INSENSITIVE`）：
```
^\s*i am reaching out because\s+
^\s*i hope you don'?t mind\s+
^\s*i'?d like to ask\s+
^\s*i would like to ask\s+
^\s*i'?d like you to\s+
^\s*i would like you to\s+
^\s*i was wondering if\s+
```

中间 filler 词（须被空白字符包围，`CASE_INSENSITIVE`，正则 `(?<=\s)WORD(?=\s)`）：
```
basically
essentially
literally
actually
```

结尾套话（新增 4 条）：
```
\blooking forward to your (response|reply|feedback)[^.]*[.!]*
\bbest regards[^.]*[.!]*
\bkind regards[^.]*[.!]*
\bhope that (makes sense|helps|clarifies)[^.]*[.!]*
```

**执行机制**：
1. 开头清理：while 循环反复应用 LOW / MEDIUM / HIGH 开头正则，直到一轮扫描无任何匹配为止（处理叠加寒暄）
2. 中间 filler 词（HIGH 档）：在循环外单独处理，匹配词组需两侧均有空格
3. 结尾套话清理：按档位累积启用对应正则，全局匹配并删除，删除后清理双空格并 strip()
4. 自动大写第一个字母
- Changes 列表格式：`[aggressiveness=TIER] 删除强寒暄: 'xxx'`、`删除软开头`、`删除 filler 词`、`删除结尾套话`；若全部无匹配则记录 `未检测到可删除的填充语`

**Scope boundary**:
- 只处理**可直接删除的社交性填充语**:开头问候、礼貌开头(please/thanks 类)、中间 filler 词、结尾客套话
- 不处理:**语义性冗长短语**(如 "in order to" → "to"),归 SemanticCompressorRule
- 不处理:**输出格式指令词**(如 "please use bullet points" → "•"),归 FormatControlRule
- 判定原则:**能直接删除而不损失信息的归本规则;只能压缩、不能删除的归 SemanticCompressorRule**

**已知局限**：
- 不支持多行/跨句的礼貌开头
- 仅处理英文模式，暂不支持多语言（中文：你好/麻烦你；法文：Bonjour/Pourriez-vous）
- 无法识别需要保留开头的场景（如客服/正式写作语境）
- 无法检测语义等价的改写表达（如"hope that was useful"未列入固定模式）

**验证用例**：

用例 A（LOW）：
- 输入：`"Hello, write a Python function to sort a list. I hope this helps!"`
- 期望输出：`"Write a Python function to sort a list."`
- 期望改动：`["[aggressiveness=LOW] 删除强寒暄: 'Hello,'", "[aggressiveness=LOW] 删除结尾套话: 'I hope this helps!'"]`

用例 B（HIGH）：
- 输入：`"Hi! I was wondering if you could explain how this basically works. Best regards!"`
- 期望输出：`"Explain how this works."`
- 期望改动：包含删除强寒暄、删除软开头、删除 filler 词 basically、删除结尾套话 Best regards

---

### 2.2 ChineseFillerRemovalRule
✅ 已完成并测试（v1.8.1）

**功能说明：**
BetterPrompt 的第一条中文规则，独立于英文 `FillerRemovalRule`，未改造任何现有英文规则类。规则入口先做语言门控：检测输入是否含 `一-鿿` 汉字，纯英文输入直接 no-op 返回，Changes 记录 `未检测到中文,跳过`，不干扰英文链路。含中文时按 `aggressiveness` 参数三档累积清理中文社交客套，并共享 `ProtectedTextProcessor` 保护 fenced code / inline code / quoted text。

**参数：** `aggressiveness`（int，0-100，默认 50 = MID）

**三档行为差异**（`ChineseFillerRemovalRule.java`，累积式）：

**LOW（0-30）** — 独立客套：

自谦（必须在句首或分句边界，后面同样以边界收尾才删）：
```
我是一个愚蠢的学生
我是个笨学生
我比较笨
我可能问得比较蠢
```

独立开场（同样要求边界收尾，避免误吞"我有一个问题不会做"这类整句）：
```
我有一个问题
我想问一下
我想请教一下
请问一下
```

结尾客套（分句边界前后夹住，长短语优先于短短语以防被吞成子串）：
```
谢谢啦 / 谢谢你 / 多谢 / 谢谢
辛苦了 / 拜托了 / 麻烦你了 / 麻烦了
```

**MID（31-70）** — LOW + 句首礼貌前缀：

前缀（只在句首或分句开头裁，后面必须紧跟实际内容）：
```
请 / 麻烦 / 劳驾 / 帮我
```

其中 `麻烦(?!你?了)` 用负向前视避免误吃 `麻烦你了`/`麻烦了` 这类结尾客套；后者应由 LOW 结尾客套整体删除，不能被 MID 拆成"你了"/"了"。

**HIGH（71-100，默认不开）** — MID + 礼貌包裹壳：

壳结构（拆掉外层壳，保留中间真实请求 X；中间 X 至少 2 个字符，且不能跨越分句边界；长壳排在短壳前避免"可以"抢先匹配掉"你可以"前缀）：
```
你可以X吗 / 你知道X吗 / 你能X吗 / 能不能X / 可以X吗
```

**绝对不删清单：**

以下含语义/指令意图的表达即使表面像客套，命中也放弃删除，宁可漏删不误伤：

- 技能/知识状态：`我不会` / `我不太懂` / `我对这个知识点完全不熟悉` / `我学的是`
- 指令类：`不要给我答案` / `先不要给我思路和代码` / `提示我一下` / `先自己想一想` / `配合图片` / `一步一步` / `给我思路和公式`

当前所有删除模式都是字面短语，与本清单无重叠；`overlapsProtected(...)` 校验作为未来新增删除模式时的兜底。

**执行机制：**
1. 语言门控：无中文直接 no-op；Changes 记录 `未检测到中文,跳过`
2. 通过 `ProtectedTextProcessor.transformOutsideProtectedText(...)` 只处理未保护片段
3. 与英文 `FillerRemovalRule` 一致的 progress loop：LOW / MID / HIGH 各档删除逐轮扫描，让删除产生的新边界能被下一轮继续消化（例如删掉句首自谦后，下一句开场就露到 `^`，可以继续删）
4. 每处具体删除写入 Changes，格式沿用现有规则风格：`[aggressiveness=TIER] 删除自谦/独立开场/结尾客套/礼貌前缀: '...'` 或 `[aggressiveness=HIGH] 拆除礼貌壳: 'shellOpen X 吗' → 'X'`
5. 末尾做最小化的残余标点清理（开头/结尾孤立空白与逗号、连续中英文逗号折叠为单个），不做通用标点规范化，避免误伤 `...` 等已有标点

**Changes 消息示例：**
- `[aggressiveness=MID] 删除自谦: '我是一个愚蠢的学生'`
- `[aggressiveness=MID] 删除独立开场: '我想问一下'`
- `[aggressiveness=MID] 删除礼貌前缀: '请'`
- `[aggressiveness=MID] 删除结尾客套: '谢谢'`
- `[aggressiveness=HIGH] 拆除礼貌壳: '你可以解释递归吗' → '解释递归'`
- 无匹配时：`[aggressiveness=TIER] 未检测到可删除的中文客套`
- 纯英文时：`未检测到中文,跳过`

**Scope boundary：**
- 只处理中文社交客套的直接删除（自谦 / 独立开场 / 结尾谢意 / 句首礼貌前缀 / 礼貌包裹壳）
- 不处理英文 filler，归 `FillerRemovalRule`
- 不做中文语义压缩（等价短语替换），未来归 `ChineseSemanticCompressorRule`（待评估）
- 不做中文句子切分升级（`.?!` → `。？！`），未来独立评估
- 判定原则：能直接删除而不损失语义的归本规则；含语义/指令意图的短语列入"绝对不删清单"

**注册与前端：**
- `RuleRegistryConfig` 中在 `FillerRemovalRule` 之后注册，执行顺序 2；前端 `state.rules` / `RULE_ORDER` / `RULE_LEVEL` / `RULE_INFO` 及 `index.html` 规则卡片同步；默认启用
- benchmark 端 `DefaultRuleConfigs.frontendDefaults()` 同步补上（首跑漏配曾导致 `triggeredCount = 0`，详见 DEVLOG 决策日志 2026/7/8 第二条）

**已知局限：**
- 短语表固定，不识别未列举的中文客套；后续扩大本地中文 filler corpus
- 只处理简体中文；繁体中文与常见拼写变体的归一化属于后续升级方向
- 独立客套判定依赖标点边界启发式（`。！？，、；：` 与空白），不做句法/依存分析
- 与英文 `FillerRemovalRule` 目前分别注册，未来可能合并为统一的多语社交客套清理入口
- 已保护 fenced code blocks / inline code / quoted text；仍不保护 JSON-like blocks outside fenced code 与 Markdown tables

**验证用例：**

用例 A（MID，独立客套 + 前缀）：
- 输入：`我是一个愚蠢的学生,我想问一下,请解释一下递归是什么。谢谢!`
- 期望输出：`解释一下递归是什么。`
- 期望改动：包含 `删除自谦`、`删除独立开场`、`删除礼貌前缀 '请'`、`删除结尾客套 '谢谢'`

用例 B（纯英文，语言门控）：
- 输入：`Please explain recursion.`
- 期望输出：`Please explain recursion.`（原样返回）
- 期望改动：`未检测到中文,跳过`

用例 C（绝对不删清单不被误伤）：
- 输入：`请我不会Python,提示我一下就好。`
- 期望（MID）：`我不会Python,提示我一下就好。`（只删句首"请"，`我不会` 与 `提示我一下` 都在不删清单里）

**benchmark 结果（v1.8.1）：**

- 在 16 条真实中文 prompt 上跑 benchmark，平均压缩率从 v1.8.0 的 **0.0% 提升到 3.6%**
- Chinese Filler Removal 在 3/16 条上触发，触发时平均省 5 token，单条最高压缩率 32.1%
- 这是真实中文 prompt 上的诚实数字（未使用自造压力样本）；对比 v1.8.0 记录的英文压力样本 22.1%，可以看出真实中文 prompt 本身就比英文简洁、客套少，中文优化天花板天然低于英文
- 详见 "十一、Benchmark 评测能力与关键发现" 的 v1.8.1 章节

**执行顺序：**
当前注册顺序为：`FillerRemovalRule → ChineseFillerRemovalRule → CaseNormalizerRule → TaskAnalyzerRule`。两条 filler 规则职责隔离——英文规则处理英文社交填充语，中文规则处理中文社交客套；由各自的语言门控保证只处理"该处理的输入"。

---

### 2.3 CaseNormalizerRule
✅ 已完成并测试

**功能说明：**
保守修复明显全大写的 prompt，将其转换为 sentence case，使输入文本更稳定、更易读。第一版只在大写英文字母比例达到阈值时触发，避免误改普通混合大小写文本。

**参数：**
- `uppercaseRatioThreshold`：大写英文字母比例阈值，默认 `0.9`
- `minLetters`：参与判断的最少英文字母数量，默认 `8`

**执行逻辑：**
1. inputText 为 null 时视为空字符串
2. 只统计英文字母 `A-Z` 和 `a-z`，忽略数字、空格和标点
3. 如果英文字母总数小于 `minLetters`，不进行处理
4. 计算大写英文字母数量 / 全部英文字母数量
5. 如果比例小于 `uppercaseRatioThreshold`，保持原文不变
6. 如果比例大于等于 `uppercaseRatioThreshold`，将文本转换为 sentence case
7. sentence case 转换逻辑为：整体转小写，再将文本开头以及 `.`, `?`, `!` 后的第一个英文字母转为大写
8. tokensBefore / tokensAfter 使用 `TokenCounter.count()` 统计真实 BPE token

**Changes 消息：**
- 转换时：`[caseNormalizer] 检测到明显全大写输入，已转换为 sentence case`
- 参数记录：`[caseNormalizer] uppercaseRatioThreshold=0.9, minLetters=8`
- 未转换时：`[caseNormalizer] 未检测到明显全大写输入，无需处理`
- 输入为空时：`[caseNormalizer] 输入为空，无需处理`

**Scope boundary:**
- 只处理明显全大写 prompt 的大小写规范化
- 不删除词，归 FillerRemovalRule 或未来相关规则
- 不压缩短语，归 SemanticCompressorRule
- 不处理空格和空行，归 StructureMinimizerRule
- 不处理标点，归 PunctuationNormalizerRule
- 不删除重复句，归 DuplicateSentenceRemoverRule
- 不处理句内重复短语，未来归 DuplicatePhraseReducerRule
- 不处理格式要求，归 FormatControlRule 或 OutputFormatDeduplicatorRule

**已知局限：**
- 第一版仍可能把全大写文本中的专有名词改成小写，例如 `JAVA` → `java`
- 不会智能保护 OpenAI、JavaScript、GitHub、REST API、JSON、SQL 等专有名词或缩写
- 已保护 Markdown fenced code blocks 和 inline code
- 已保护 quoted text；仍不保护未 fenced 的 JSON-like blocks、Markdown tables 或 custom delimiters
- 不处理普通混合大小写文本
- 不适合创意写作或强调性全大写文本

**验证用例：**
- 输入：`"PLEASE EXPLAIN HOW ARRAYS WORK. GIVE ONE EXAMPLE."`
- 期望输出：`"Please explain how arrays work. Give one example."`
- 期望改动：
  - `"[caseNormalizer] 检测到明显全大写输入，已转换为 sentence case"`
  - `"[caseNormalizer] uppercaseRatioThreshold=0.9, minLetters=8"`

**不触发用例：**
- 输入：`"Explain REST API and JSON parsing."`
- 期望输出：`"Explain REST API and JSON parsing."`
- 原因：不是明显全大写输入

**执行顺序：**
当前注册顺序为：`FillerRemovalRule → ChineseFillerRemovalRule → CaseNormalizerRule → TaskAnalyzerRule`。先删除英文和中文社交填充语（两条 filler 规则通过各自的语言门控只处理该处理的输入），再规范明显全大写输入，最后进行任务类型识别。

---

### 2.4 TaskAnalyzerRule
🔧 已实现但有已知局限（基于关键词匹配，非 ML 分类器）

**支持的任务类型及关键词**（`TaskAnalyzerRule.java`，按优先级顺序）：

| 优先级 | 类型 | 关键词（命中其一即分类，toLowerCase 匹配） |
|-------|------|------------------------------------------|
| 1 | DEBUG | error, bug, fix, not working, issue, exception, crash, wrong, broken, fail, doesn't work, won't work |
| 2 | WRITING | write an email, write a letter, write an essay, write a paragraph, write an article, draft, blog post |
| 3 | CODING | write code, write a function, write a class, write a program, code, function, implement, program, class, algorithm, method, loop, variable, array, syntax |
| 4 | EXPLAIN | explain, what is, how does, describe, understand, definition, what are, how do, why does, what does |
| 5 | COMPARE | compare, difference, vs, versus, better, pros and cons, similarities, which is |
| 默认 | GENERAL | 无关键词命中时使用 |

v1.6.2 修复了 WRITING prompt 被 CODING 的 broad `write` keyword 抢先匹配的问题；例如 `Write an email...` 应分类为 WRITING。该修复仍是关键词优先级 / broad keyword matching 的稳定性修复，不是新增 ML 分类器。

**注意**：DEBUG 比 CODING 优先级高（"fix" 和 "write code" 都存在时，因 DEBUG 先检查，会分类为 DEBUG）

**复杂度判断规则**（使用 `TokenCounter.wordCount()`，与 BPE token 数解耦）：
- < 15 词 → `LOW`
- 15–40 词 → `MEDIUM`
- > 40 词 → `HIGH`

**分类结果记录方式**：
- 任务类型和复杂度只记录在 StepResult changes 中，便于可见性和调试
- `outputText` 保持等于 `inputText`
- 不追加 `[Task: ... | Complexity: ...]` 元数据标签

**Changes 列表格式**：
```
检测到任务类型: CODING（匹配关键词: 'write'）
复杂度评估: LOW（词数: 7）
```
若无匹配关键词：`检测到任务类型: GENERAL（无匹配关键词，使用默认值）`

**已知局限**（代码注释）：
- 关键词匹配精度有限（含 "write" 的 DEBUG prompt 可能被错误分类）
- 复杂度仅用词数评估，不考虑词汇多样性、子任务数量等
- 当前只记录分析结果，不修改 prompt 文本；下游 Rule 目前不读取任务类型
- 不支持多标签分类（如 CODING + EXPLAIN 同时成立时）

**验证用例**：
- 输入：`"Write a Python function to sort a list."` （7 词）
- 期望输出：`"Write a Python function to sort a list."`
- 期望改动：`["检测到任务类型: CODING（匹配关键词: 'write'）", "复杂度评估: LOW（词数: 7）"]`

---

### 2.5 SemanticCompressorRule
✅ 已完成并测试（代码注释标注为"real algorithm"）

**参数**：`compressionLevel`（int，0–100，默认 50）

**匹配方式**：全局大小写不敏感（`(?i)` + `Pattern.quote()`），累积叠加（MEDIUM 包含 LOW，HIGH 包含 MEDIUM）

**LOW（0–30）— 8 组安全替换**：
| 原始短语 | 替换为 |
|---------|--------|
| in order to | to |
| due to the fact that | because |
| at this point in time | now |
| in the event that | if |
| a large number of | many |
| on a daily basis | daily |
| in the near future | soon |
| with regard to | regarding |

**MEDIUM（31–70）— 在 LOW 基础上新增 11 组（共 19 组）**：
| 原始短语 | 替换为 |
|---------|--------|
| as a result of | because of |
| in spite of the fact that | although |
| for the purpose of | to |
| with the exception of | except |
| in close proximity to | near |
| in terms of | regarding |
| make a decision | decide |
| take into consideration | consider |
| come to the conclusion | conclude |
| it is important to note that | note that |
| it is important to note | note |

> 注：`"it is important to note that"` 列在 `"it is important to note"` 之前，防止较短模式先匹配导致 `"that"` 残留

**HIGH（71–100）— 在 MEDIUM 基础上新增 10 组（共 29 组）**：
| 原始短语 | 替换为 |
|---------|--------|
| whether or not | whether |
| each and every | every |
| first and foremost | first |
| the fact that | that |
| in the process of | while |
| at the present time | currently |
| has the ability to | can |
| is able to | can |
| very unique | unique |
| completely eliminate | eliminate |

**Changes 列表格式**：`[compressionLevel=TIER] 'verbose phrase' → 'compressed'`；若无命中记录 `未找到可替换的冗余词组`

**Scope boundary**:
- 只处理**语义性冗长短语**的等价压缩(如 "in order to" → "to","due to the fact that" → "because")
- 不处理:**可直接删除的社交语**(如 "please"、"hello"),归 FillerRemovalRule
- 不处理:**输出格式指令词的符号化**(如 "use bullet points" → "•"),归 FormatControlRule
- 判定原则:**输入和输出语义完全等价、仅长度变短**才属于本规则

**已知局限**（代码注释）：
- 替换表固定，无法检测未列举的冗余表达
- 已保护 Markdown fenced code blocks、inline code 和 quoted text
- 仍不保护 proper nouns、未 fenced 的 JSON-like blocks、Markdown tables 或 custom delimiters

**验证用例**：
- 输入：`"I need to write code in order to sort the array, due to the fact that it is slow."`（compressionLevel=50，MID）
- 期望输出：`"I need to write code to sort the array, because it is slow."`
- 期望改动：`["[compressionLevel=MEDIUM] 'in order to' → 'to'", "[compressionLevel=MEDIUM] 'due to the fact that' → 'because'"]`

---

### 2.6 StructureMinimizerRule
✅ 已实现（real algorithm）

**四步清理逻辑**（`StructureMinimizerRule.java`，按实际执行顺序）：

1. **清理每行尾部空格**：`lines().map(String::stripTrailing)` 后用 `\n` 重新拼接
   - 触发条件：任何行末尾有空格或 Tab
   - Change 消息：`[structureMinimizer] 清理每行尾部空格`

2. **折叠多余空行**：正则 `(\r?\n){3,}` → `\n\n`（3 个或以上连续换行折叠为 2 个）
   - 触发条件：存在 3 个以上连续换行符
   - Change 消息：`[structureMinimizer] 折叠多余空行`

3. **折叠多余空格**：正则 `[ \t]{2,}` → ` `（多个连续空格或 Tab 折叠为单空格）
   - 触发条件：存在 2 个或以上连续空格/Tab
   - Change 消息：`[structureMinimizer] 折叠多余空格`

4. **清理首尾空白**：`result.strip()`
   - 触发条件：文本首部或尾部有空白字符
   - Change 消息：`[structureMinimizer] 清理首尾空白`

**跳过条件**：若以上四步均无变化，Changes 列表记录 `Structure is already clean, no changes needed`

**已知局限**（代码注释）：
- 不检测冗余 Markdown 标题、重复分隔符（`----`）
- 不折叠深度嵌套的列表
- 不删除空列表项或空表格单元格
- 不检测复制粘贴产生的重复段落

**验证用例**：
- 输入：`"Write a   function\n\n\n\nto sort  a list."`（含多余空格和 3 个以上空行）
- 期望输出：`"Write a function\n\nto sort a list."`
- 期望改动：`["[structureMinimizer] 折叠多余空行", "[structureMinimizer] 折叠多余空格"]`

---

### 2.7 DuplicateSentenceRemoverRule
✅ 已完成并测试

**功能说明：**
删除 prompt 中完全重复的完整句子，减少重复表达造成的 token 浪费，同时保留第一次出现的句子。

**参数：**
- `caseInsensitive`：是否忽略大小写判断重复，默认 true
- `keepFirst`：是否保留第一次出现的句子，默认 true

**执行逻辑：**
1. inputText 为 null 时视为空字符串
2. 使用简单英文句子切分规则识别句子，句末标点包括 `.`, `?`, `!`
3. 对每个句子生成 normalized sentence，用于重复判断
4. normalize 过程包括 trim、折叠多余空白、去掉句尾 `.`, `?`, `!`，并在 caseInsensitive=true 时转小写
5. 使用 LinkedHashSet 按顺序记录已经出现过的 normalized sentence
6. 第一次出现的句子保留，后续重复句删除
7. 输出时保留第一次出现句子的原始文本
8. tokensBefore / tokensAfter 使用 `TokenCounter.count()` 统计真实 BPE token

**Changes 消息：**
- 删除重复句时：`[duplicateSentenceRemover] 删除重复句: "Explain arrays."`
- 删除完成后：`[duplicateSentenceRemover] 共删除 N 个重复句`
- 未检测到重复时：`[duplicateSentenceRemover] 未检测到重复句`
- 输入为空时：`[duplicateSentenceRemover] 输入为空，无需处理`

**Scope boundary:**
- 只删除完整重复句子
- 不处理句内重复短语，未来归 DuplicatePhraseReducerRule
- 不处理语义相似但文字不同的句子
- 不处理语义重复的输出约束，归 ConstraintDeduplicatorRule
- 不处理空格和空行，归 StructureMinimizerRule
- 不处理格式要求，归 FormatControlRule 或 OutputFormatDeduplicatorRule
- 不做摘要

**已知局限：**
- 第一版只处理完全重复句，不处理近似重复句
- 简单句子切分可能被缩写、URL、版本号或代码片段干扰
- 不保护代码块、JSON、Markdown 表格和引号内容
- 可能无法识别改写后的重复意图，例如 “Explain arrays.” 和 “Please explain arrays.”

**验证用例：**
- 输入：`"Explain arrays. Explain arrays. Give one example."`
- 期望输出：`"Explain arrays. Give one example."`
- 期望改动：
  - `"[duplicateSentenceRemover] 删除重复句: \"Explain arrays.\""`
  - `"[duplicateSentenceRemover] 共删除 1 个重复句"`

**执行顺序：**
当前注册顺序为：`StructureMinimizerRule → DuplicateSentenceRemoverRule → PunctuationNormalizerRule`。先清理空格和结构，再判断重复句，可以提高重复检测稳定性。

---

### 2.8 DuplicatePhraseReducerRule
✅ 已完成并测试

**功能说明：**
删除同一句内部连续重复出现的词或短语，减少重复 token。第一版只处理连续重复的 unigram、bigram 和 trigram，不进行语义相似判断。

**参数：**
- `maxPhraseLength`：最大检测短语长度，默认 `3`；第一版限制在 1–3
- `caseInsensitive`：是否忽略大小写判断重复，默认 true

**执行逻辑：**
1. inputText 为 null 时视为空字符串
2. 对句子内部按空白切分 token
3. 比较时对 token 做 normalize：去掉前后常见标点，并在 caseInsensitive=true 时转小写
4. 输出时保留第一次出现片段的原始文本
5. 从 `maxPhraseLength` 到 1 递减检测连续重复 n-gram
6. 若检测到连续重复片段，只保留第一次出现，删除第二次连续重复片段
7. 支持常见连续重复词，例如 `simple simple`
8. 支持连续重复短语，例如 `step by step step by step`
9. tokensBefore / tokensAfter 使用 `TokenCounter.count()` 统计真实 BPE token

**Changes 消息：**
- 删除重复短语时：`[duplicatePhraseReducer] 删除重复短语: "step by step"`
- 删除完成后：`[duplicatePhraseReducer] 共删除 N 个重复短语`
- 未检测到重复时：`[duplicatePhraseReducer] 未检测到连续重复短语`
- 输入为空时：`[duplicatePhraseReducer] 输入为空，无需处理`

**Scope boundary:**
- 只处理同一句内部连续重复词或短语
- 不处理完整重复句，归 DuplicateSentenceRemoverRule
- 不处理非连续重复
- 不处理语义相似但文字不同的短语
- 不处理语义重复的输出约束，归 ConstraintDeduplicatorRule
- 不处理格式要求去重，归 OutputFormatDeduplicatorRule
- 不处理空格和空行，归 StructureMinimizerRule
- 不处理标点规范化，归 PunctuationNormalizerRule
- 不处理冗长短语等价替换，归 SemanticCompressorRule
- 不做摘要

**已知局限：**
- 第一版只处理连续重复短语，不处理非连续重复
- 第一版不判断语义相似关系
- 可能误删强调性重复，例如 `very very important`
- 简单 token 切分可能被复杂标点、代码片段、URL 或 Markdown 结构干扰
- 已保护 Markdown fenced code blocks 和 inline code
- 已保护 quoted text；仍不保护未 fenced 的 JSON-like blocks、Markdown tables 或 custom delimiters
- 前端 Before/After diff 高亮在重复短语场景下可能只高亮部分删除内容，后续需要单独升级 diff visualization

**验证用例：**
- 输入：`"Explain this step by step step by step."`
- 期望输出：`"Explain this step by step."`
- 期望改动：
  - `"[duplicatePhraseReducer] 删除重复短语: \"step by step\""`
  - `"[duplicatePhraseReducer] 共删除 1 个重复短语"`

**另一个验证用例：**
- 输入：`"Please explain explain arrays."`
- 期望输出：`"Please explain arrays."`

**执行顺序：**
当前注册顺序为：`DuplicateSentenceRemoverRule → DuplicatePhraseReducerRule → PunctuationNormalizerRule`。先删除完整重复句，再删除句内连续重复短语，最后规范标点。

---

### 2.9 PunctuationNormalizerRule
✅ 已完成并测试

**无参数**

**三步正则处理**（`PunctuationNormalizerRule.java`，按实际执行顺序）：

1. **压缩重复感叹号**：正则 `!{2,}` → `!`
   - 触发条件：存在 2 个或以上连续感叹号
   - Change 消息：`[punctuationNormalizer] 压缩重复感叹号: '!!' → '!'`

2. **压缩重复问号**：正则 `\?{2,}` → `?`
   - 触发条件：存在 2 个或以上连续问号
   - Change 消息：`[punctuationNormalizer] 压缩重复问号: '??' → '?'`

3. **规范省略号**：正则 `\.{4,}` → `...`
   - 触发条件：存在 4 个或以上连续英文句点
   - Change 消息：`[punctuationNormalizer] 规范省略号: '....' → '...'`

**跳过条件**：若三步均无变化，Changes 列表记录 `[punctuationNormalizer] 未检测到需要规范化的标点`

**已知局限**：
- 不处理中文标点（！！！→！）
- 不处理混合标点（!? 或 ?!）
- 已保护 Markdown fenced code blocks 和 inline code 内的标点
- 已保护 quoted text；仍不保护未 fenced 的 JSON-like blocks、Markdown tables 或 custom delimiters

**验证用例**：
- 输入：`"Is this correct?? I'm sure!! Let me think...."`
- 期望输出：`"Is this correct? I'm sure! Let me think..."`
- 期望改动：`["[punctuationNormalizer] 压缩重复问号: '??' → '?'", "[punctuationNormalizer] 压缩重复感叹号: '!!' → '!'", "[punctuationNormalizer] 规范省略号: '....' → '...'"]`

---

### 2.10 NumberNormalizerRule
✅ 已完成并测试

**无参数**

**完整位权解析器**（`NumberNormalizerRule.java`）：

支持词汇范围：
- ones：zero, one, two, … nineteen（共 20 个）
- tens：twenty, thirty, forty, fifty, sixty, seventy, eighty, ninety
- scales：hundred（×100）、thousand（×1000）、million（×1000000）
- 连接词 `and` 和逗号在解析前被清除

**两阶段处理**（按顺序执行）：

1. **百分比优先**：先用 `PERCENT_PATTERN`（数字词组 + `percent` / `percentage`）替换
   - 示例：`fifty percent` → `50%`

2. **普通数字**：再用 `NUMBER_PHRASE_PATTERN`（纯数字词组）替换
   - 示例：`two hundred and fifty three` → `253`
   - 示例：`one million two hundred thousand` → `1200000`

**解析算法**（`parseNumberPhrase()`）：
- 维护两个累加器：`current`（当前段）、`result`（已完成段）
- 遇到 `hundred`：`current = current * 100`（current 为 0 时视为 1）
- 遇到 `thousand`：`result += current * 1000`，重置 `current = 0`
- 遇到 `million`：`result += current * 1000000`，重置 `current = 0`
- 最终返回 `result + current`

**Changes 消息**：`[numberNormalizer] 'matched phrase' → 'numeric'`；若无命中：`[numberNormalizer] 未检测到可转换的英文数字`

**已知局限**：
- 不支持序数词（first, second → 1st, 2nd）
- 不支持小数（one point five → 1.5）
- 已保护 Markdown fenced code blocks 和 inline code
- 已保护 quoted text；仍不保护未 fenced 的 JSON-like blocks、Markdown tables 或 custom delimiters

**验证用例**：

| 输入 | 期望输出 |
|------|---------|
| `"I need two hundred tokens"` | `"I need 200 tokens"` |
| `"Use fifty percent of the budget"` | `"Use 50% of the budget"` |
| `"two hundred and fifty three steps"` | `"253 steps"` |
| `"one million rows in the database"` | `"1000000 rows in the database"` |

---

## 三、Level 2 优化规则

### 3.1 OutputFormatDeduplicatorRule
✅ 已完成并测试

**功能说明：**
删除重复输出格式要求，同时保留每种格式类型第一次出现的要求。它和 `FormatControlRule` 互补：本规则负责去重，`FormatControlRule` 负责把部分格式指令压缩成更短符号。

**当前支持格式类型：**
- `BULLET_LIST`
- `NUMBERED_LIST`
- `TABLE`
- `JSON`
- `MARKDOWN`
- `CODE_BLOCK`

**执行逻辑：**
1. inputText 为 null 时视为空字符串
2. 使用 `ProtectedTextProcessor`，只处理 Markdown fenced code blocks、inline code 和 quoted text 之外的普通文本
3. 将普通文本按保守英文句子规则切分
4. 判断每个句子是否是输出格式要求，并映射到 format type
5. 每个 format type 保留第一次出现的句子
6. 删除同一 format type 后续重复句子
7. 不同 format type 之间不会互相去重

**Changes 消息：**
- 首次保留：`[outputFormatDeduplicator] 保留格式要求 BULLET_LIST: "..."`
- 删除重复：`[outputFormatDeduplicator] 删除重复格式要求 BULLET_LIST: "..."`
- 删除完成：`[outputFormatDeduplicator] 共删除 N 个重复输出格式要求`
- 无重复：`[outputFormatDeduplicator] 未检测到重复输出格式要求`

**Scope boundary:**
- 只处理重复输出格式要求
- 不做 AI 语义级去重
- 不做格式冲突检测，例如 JSON 和 bullet points 可以同时保留
- 不删除不同 format type 之间的要求
- 不修改 Markdown fenced code blocks 或 inline code

**验证用例：**
- 输入：`"Explain recursion. Please use bullet points. Answer as a list. Give me bullet points."`
- 期望输出：`"Explain recursion. Please use bullet points."`

**执行顺序：**
当前注册顺序为：`OutputFormatDeduplicatorRule → ConstraintDeduplicatorRule → InstructionConflictDetectorRule → SentenceBudgetRule → LengthControlRule → FormatControlRule`。

---

### 3.2 ConstraintDeduplicatorRule
✅ 已完成并测试（v1.5.8）

**功能说明：**
删除重复的输出约束要求，同时保留每种约束类型第一次出现的句子。它不处理输出格式要求（由 `OutputFormatDeduplicatorRule` 负责）、不处理完全重复句子（由 `DuplicateSentenceRemoverRule` 负责），也不处理冲突指令。

**当前支持约束类型：**
- `CONCISE`：简洁回答，例如 `Be concise.`、`Keep it short.`、`Make the answer brief.`
- `DETAILED`：详细回答，例如 `Give a detailed answer.`、`Explain in detail.`
- `STEP_BY_STEP`：一步步解释，例如 `Explain step by step.`、`Show each step.`
- `SIMPLE`：简单易懂，例如 `Keep it simple.`、`Use simple language.`
- `EXAMPLES`：给例子，例如 `Give examples.`、`Include examples.`

**执行逻辑：**
1. 使用 `ProtectedTextProcessor`，只处理 Markdown fenced code blocks、inline code 和 quoted text 外部文本
2. 将普通文本按 sentence-level 切分
3. 每个句子检测是否属于某个 `ConstraintType`
4. 每个 `ConstraintType` 第一次出现时保留该句
5. 同一 `ConstraintType` 后续重复句会被删除
6. 非 constraint 句子永远保留，不同 constraint type 之间不会互相去重

**Changes 消息：**
- 保留时：`[constraintDeduplicator] 保留约束 CONCISE: "Be concise."`
- 删除时：`[constraintDeduplicator] 删除重复约束 CONCISE: "Keep it short."`
- 删除总结：`[constraintDeduplicator] 共删除 N 个重复输出约束`
- 无重复：`[constraintDeduplicator] 未检测到重复输出约束`
- 输入为空：`[constraintDeduplicator] 输入为空，无需处理`

**已知局限：**
- 只使用规则/正则，不做 LLM 判断
- 只覆盖当前五类英文输出约束
- 不做跨语言检测
- 不做 conflict detection，例如 concise vs detailed 目前会分别保留
- 已保护 quoted text；仍不保护 JSON-like blocks outside fenced code、Markdown tables

**未来升级：**
- semantic similarity matching for paraphrased constraints
- 多语言 constraint detection
- 扩展本地 constraint pattern corpus
- 支持更多约束类型，例如 `FORMAL`、`CASUAL`、`BEGINNER_FRIENDLY`、`EXPERT_LEVEL`、`NO_CODE`、`CODE_ONLY`

**验证用例：**
- 输入：`Explain recursion. Be concise. Keep it short. Make the answer brief. Give examples. Include examples. Explain step by step. Show each step.`
- 期望输出：`Explain recursion. Be concise. Give examples. Explain step by step.`
- 测试：`ConstraintDeduplicatorRuleTest`
- 验证结果：compile BUILD SUCCESS，rule test passed

**执行顺序：**
当前注册顺序为：`OutputFormatDeduplicatorRule → ConstraintDeduplicatorRule → InstructionConflictDetectorRule → SentenceBudgetRule → LengthControlRule → FormatControlRule`。

---

### 3.3 InstructionConflictDetectorRule
🔧 部分完成（v1.5.9）

**功能说明：**
检测 prompt 中潜在互相冲突的输出要求。第一版只检测，不修改 prompt，不删除冲突文本，`outputText == inputText`，`tokensSaved = 0`，用于提高 pipeline 的安全性、可解释性和诊断能力。

**支持的冲突类型：**

| 冲突类型 | 示例 |
|---------|------|
| `CONCISE` vs `DETAILED` | `Be concise. Give a detailed explanation.` |
| `ONE_SENTENCE` vs `STEP_BY_STEP` | `Answer in 1 sentence. Explain step by step.` |
| `JSON` vs `MARKDOWN` | `Respond in JSON. Use Markdown format.` |

**执行逻辑：**
1. inputText 为 null 时视为空字符串
2. 使用 `ProtectedTextProcessor`，只检测 Markdown fenced code blocks、inline code 和 quoted text 外部文本
3. 使用 pattern 检测各 instruction type
4. 每种 instruction type 只记录第一次命中，避免 changes 过长
5. 如果一个 conflict pair 两边都命中，则记录冲突
6. `outputText` 保持不变
7. `tokensSaved` 为 0

**Changes 消息示例：**
- `[instructionConflictDetector] CONCISE 命中: "Be concise."`
- `[instructionConflictDetector] DETAILED 命中: "Give a detailed explanation."`
- `[instructionConflictDetector] 检测到潜在冲突: CONCISE 与 DETAILED`
- `[instructionConflictDetector] 未检测到明显指令冲突`

**验证用例：**
- 输入：`Be concise. Give a detailed explanation. Answer in 1 sentence. Explain step by step. Respond in JSON. Use Markdown format.`
- 期望：`outputText` 不变，检测出三组冲突，`tokensSaved = 0`
- 测试：`InstructionConflictDetectorRuleTest`
- 验证结果：compile BUILD SUCCESS，targeted test passed

**已知局限：**
- 第一版不自动 resolve，只做检测
- 依赖固定 pattern，无法识别所有 paraphrase
- 不做 severity scoring
- 不生成建议改写
- 暂不支持多语言冲突检测

**未来升级：**
- Resolver mode
- Severity scoring
- Suggestion-only conflict resolution
- More conflict pairs
- 扩展本地 conflict pattern corpus
- 支持从 JSON/YAML 加载 conflict patterns

**执行顺序：**
当前注册顺序为：`OutputFormatDeduplicatorRule → ConstraintDeduplicatorRule → InstructionConflictDetectorRule → SentenceBudgetRule → LengthControlRule → FormatControlRule`。

---

### 3.4 SentenceBudgetRule

Implemented, but disabled by default in the frontend because it is a hard truncation rule. It remains registered in `RuleRegistryConfig` and visible in the UI; users can manually enable it when they intentionally want sentence-count truncation. It is not protected-text-aware yet.
✅ 已完成并测试

**功能说明：**
按句子数量限制 prompt 长度。若 prompt 的句子数超过 `maxSentences`，则保留前 N 个完整句子，并在末尾追加 `...`。

**参数：**
- `maxSentences`：最大保留句子数，默认 3；若传入 ≤ 0，则重置为 3

**执行逻辑：**
1. inputText 为 null 时视为空字符串
2. 使用简单英文句子切分规则识别句子，句末标点包括 `.`, `?`, `!`
3. 如果句子数 ≤ maxSentences，文本保持不变
4. 如果句子数 > maxSentences，保留前 maxSentences 个句子
5. 截断后追加 `...`
6. tokensBefore / tokensAfter 使用 `TokenCounter.count()` 统计真实 BPE token

**Changes 消息：**
- 截断时：`[sentenceBudget] 保留前 N 句 (原 M 句)`
- 无需截断：`[sentenceBudget] 句子数 M ≤ maxSentences N，无需截断`
- 输入为空：`[sentenceBudget] 输入为空，无需处理`

**Scope boundary:**
- 只按句子数量限制 prompt 长度
- 不按词数截断，归 LengthControlRule
- 不按 token 截断
- 不总结内容
- 不判断句子重要性
- 不删除重复句，归 DuplicateSentenceRemoverRule

**已知局限：**
- 第一版只保留前 N 句，不判断句子重要性
- 简单句子切分可能被缩写、URL、版本号或代码片段干扰
- 不保护代码块、JSON、Markdown 表格和引号内容
- 不会自动保留末尾关键要求

**验证用例：**
- 输入：`"Explain recursion. Give examples. Mention edge cases. Keep it simple."`
- 参数：`maxSentences=2`
- 期望输出：`"Explain recursion. Give examples. ..."`
- 期望改动：`"[sentenceBudget] 保留前 2 句 (原 4 句)"`

---

### 3.5 LengthControlRule

Implemented, but disabled by default in the frontend because it is a final hard word-budget guard. It remains registered in `RuleRegistryConfig` and visible in the UI; users can manually enable it when they intentionally want word-budget truncation. It is not protected-text-aware yet.
✅ 已实现（real algorithm）

**参数**：`maxWords`（int，默认 50；若传入 ≤ 0 则重置为 50）

**截断逻辑**（`LengthControlRule.java`）：
- 以 `\\s+` 分割单词数组
- 取前 `maxWords` 个单词用空格拼接，末尾追加 `"..."`
- 若词数 ≤ maxWords，文本不变

**Changes 消息**：
- 截断时：`[lengthControl] 截断至 N 词 (原 M 词)`
- 无需截断：`[lengthControl] 词数 M ≤ maxWords N，无需截断`

**v1.5.0 更新**：截断阈值改用 `TokenCounter.wordCount()` 判断，
与 BPE token 数解耦（maxWords 参数语义本就是词数）。`tokensBefore` /
`tokensAfter` 仍用 `count()` 返回真实 BPE 数值供前端显示。

**v1.5.1 更新**：`LengthControlRule` 保留为最终 maxWords 硬兜底规则。它不负责按句子数量裁剪；句子数量控制由 `SentenceBudgetRule` 负责。推荐执行顺序是：`SentenceBudgetRule → LengthControlRule`。

**Scope boundary:**
- 只负责按词数预算做最终硬截断
- 不负责按句子数量裁剪，归 SentenceBudgetRule
- 不总结内容
- 不判断句子重要性

**已知局限**（代码注释）：
- 粗暴截断，不保证在句子边界处截断
- 不保留结论/指令（优先保留开头而非核心任务描述）
- 使用词数而非真实 token 数预算

**验证用例**：
- 输入：`"Write a Python function that returns the sum of all even integers in a list."` （16 词，maxWords=10）
- 期望输出：`"Write a Python function that returns the sum of all..."`
- 期望改动：`["[lengthControl] 截断至 10 词 (原 16 词)"]`

---

### 3.6 FormatControlRule
✅ 已实现（real algorithm）

**v1.5.7 更新**：
- 已接入 `ProtectedTextProcessor`
- Markdown fenced code blocks 和 inline code 内的格式字符串保持 byte-for-byte unchanged
- 只在 protected regions 外部执行格式替换

**完整替换列表**（`FormatControlRule.java`，全局大小写不敏感）：

| 原始字符串 | 替换为 |
|-----------|--------|
| `bullet points:` | `•` |
| `- bullet point:` | `•` |
| `numbered list:` | `1.` |
| `bold text:` | `**` |
| `italic text:` | `*` |
| `code block:` | ` ``` ` |
| `as follows:` | `:` |
| `the following:` | `:` |

**Changes 消息**：`[formatControl] "verbose" → "compact"`；若无命中：`[formatControl] No verbose formatting instructions found`

**Scope boundary**:
- 只处理**输出格式指令词到符号的替换**(如 "bullet points:" → "•","numbered list:" → "1.")
- 已保护 Markdown fenced code blocks 和 inline code，只处理 protected regions 外部文本
- 不处理:**一般冗长短语的语义压缩**,归 SemanticCompressorRule
- 不处理:**社交性填充语**,归 FillerRemovalRule
- 判定原则:**目标是改变输出形式(列表/加粗/代码块等)而非语义内容**才属于本规则

**已知局限**（代码注释）：
- 仅识别固定字符串，无法检测隐式格式意图（如"list the following items"）
- 不规范化混合列表标记样式

**验证用例**：
- 输入：`"Format using bullet points: apples, bananas."`
- 期望输出：`"Format using • apples, bananas."`
- 期望改动：`["[formatControl] \"bullet points:\" → \"•\""]`

---


## 本地规则语料库扩展路线图

BetterPrompt 未来会优先扩大本地 pattern / phrase pair / constraint corpus，而不是依赖外部 LLM API 来判断 filler、compression、constraint 或 conflict。核心目标是在不调用外部 API 的情况下覆盖更多真实用户输入，同时保持优化过程 zero-extra-API-call、低成本、可解释、可测试、可版本管理。

| 模块 | 当前方式 | 未来语料库扩展方向 |
|------|----------|-------------------|
| `FillerRemovalRule` | 固定正则列表 | 扩充 greeting / polite opener / closing / filler phrase corpus |
| `SemanticCompressorRule` | 固定短语替换表 | 扩充 verbose-to-concise phrase pair corpus |
| `ConstraintDeduplicatorRule` | 固定 constraint patterns | 扩充 constraint expression corpus |
| `InstructionConflictDetectorRule` | 固定 conflict patterns | 扩充 conflict pair corpus |
| `FormatControlRule` | 固定格式替换 | 扩充 format instruction corpus |
| `OutputFormatDeduplicatorRule` | 固定格式检测 pattern | 扩充 output format paraphrase corpus |

未来可以逐步把部分 pattern 从 Java 代码中外部化到 JSON / YAML 配置文件，例如：
- `filler_patterns.json`
- `semantic_compression_pairs.json`
- `constraint_patterns.json`
- `conflict_patterns.json`
- `format_patterns.json`

### 各规则未来升级方向

| Rule | 未来升级方向 |
|------|--------------|
| `FillerRemovalRule` | 多语言 filler；扩充本地 filler corpus；上下文保留模式；语义相似 filler 检测；正式写作场景保护 |
| `CaseNormalizerRule` | 保护专有名词和缩写，如 OpenAI、GitHub、JavaScript、SQL、API、JSON、HTML、CSS、GPT；更智能判断强调性全大写是否需要保留 |
| `TaskAnalyzerRule` | 更大的本地关键词库；多标签分类；可配置 domain/task keyword dictionaries；后续让 taskType / complexity 影响其他 rule |
| `SemanticCompressorRule` | 更大的本地 phrase-pair corpus；多语言短语压缩；风险等级；proper noun 保护；JSON-like blocks / Markdown tables protected text 扩展 |
| `StructureMinimizerRule` | 清理重复 Markdown 标题；清理重复分隔线；删除空 bullet；保护 Markdown tables |
| `DuplicateSentenceRemoverRule` | 近似重复句检测；更好的 sentence boundary detection；处理 e.g.、URLs、version numbers 等边界情况 |
| `DuplicatePhraseReducerRule` | 支持更长短语；避免误删强调表达如 very very important；更好的 punctuation-preserving tokenization |
| `PunctuationNormalizerRule` | 支持中文标点；处理混合标点如 ?! / !?；更细粒度的 punctuation policy |
| `NumberNormalizerRule` | 支持序数词；支持小数；支持范围表达，如 between five and ten → between 5 and 10 |
| `OutputFormatDeduplicatorRule` | 扩大 output format paraphrase corpus；支持 YAML / CSV / plain text / code-only 等更多格式类型；与 conflict detector 配合识别格式冲突 |
| `ConstraintDeduplicatorRule` | 扩大本地 constraint pattern corpus；支持 `FORMAL`、`CASUAL`、`BEGINNER_FRIENDLY`、`EXPERT_LEVEL`、`NO_CODE`、`CODE_ONLY` 等更多约束类型；支持多语言约束识别 |
| `InstructionConflictDetectorRule` | 扩大本地 conflict pattern corpus；新增 `FORMAL` vs `CASUAL`、`BEGINNER` vs `EXPERT`、`NO_CODE` vs `PROVIDE_CODE`、`NO_MARKDOWN` vs `MARKDOWN`、`SHORT_ANSWER` vs `INCLUDE_EXAMPLES`；增加 severity scoring；未来升级为 suggestion-only resolver |
| `SentenceBudgetRule` | 从保留前 N 句升级为保留重要句；根据任务类型动态调整句子预算；与 `LengthControlRule` 更清晰分工 |
| `LengthControlRule` | 从 hard truncate 升级为 smart trimming；按句子边界截断；保留 debug 错误信息、代码、核心任务句；避免切断重要上下文 |
| `FormatControlRule` | 扩充本地 format pattern corpus；识别 implicit format intent；识别 no-markdown / no-code / plain text only 等格式约束 |

---


## 四、Prompt Generator

### 4.1 模板生成（TemplatePromptGenerator）
✅ 已完成并测试

**支持的任务类型**（`VALID_TASK_TYPES`）：`CODING`、`EXPLAIN`、`DEBUG`、`WRITING`、`COMPARE`

**支持的废话程度**（`VALID_VERBOSITY_LEVELS`）：`LOW`、`MEDIUM`、`HIGH`

**模板总数量**：5 × 3 × 3 = **45 条**（每种组合固定 3 个模板变体）

**每种组合的模板数量**：

| | LOW | MEDIUM | HIGH |
|---|-----|--------|------|
| CODING | 3 | 3 | 3 |
| EXPLAIN | 3 | 3 | 3 |
| DEBUG | 3 | 3 | 3 |
| WRITING | 3 | 3 | 3 |
| COMPARE | 3 | 3 | 3 |

**各 Verbosity 级别说明**（来自类注释）：
- `LOW`：接近干净的 prompt，仅含偶尔一个 "please" / "could you"
- `MEDIUM`：包含开头问候语 + 结尾套话 + 若干冗余词组
- `HIGH`：叠加多层问候、重复礼貌表达、结尾套话，最大化"dirty"程度

**随机选取逻辑**：`candidates.get(new Random().nextInt(candidates.size()))`，每次调用随机返回 3 个变体之一

**generate() 方法**：
- 输入 taskType 和 verbosity（内部转大写拼接为键，如 `"CODING_HIGH"`）
- 若键不存在则返回 `null`（调用方需先验证参数合法性）
- `PromptGeneratorController` 在调用前已做校验，null 时返回 500

---

### 4.2 AI 生成（AiPromptGenerator）
✅ 已完成

**接口**：`generate(String taskType, String verbosity)` → `String`

**实现细节**（`AiPromptGenerator.java`）：
- 通过构造函数注入 `OpenAiChatClient`，调用 OpenAI gpt-4o-mini
- 不再直接维护 OpenAI HTTP helper，例如 `HttpClient` / request body builder / response parser
- OpenAI API key、URL 和 model 由 `OpenAiChatClient` 统一从配置读取
- system prompt（英文）：指导模型按 verbosity 控制措辞风格；HIGH = 大量问候语和 filler 词，MEDIUM = 适量礼貌用语，LOW = 简洁直接
- user message（英文）：`"Generate a {taskType} prompt with verbosity level {verbosity}."`
- 输出为英文 prompt，覆盖 CODING / EXPLAIN / DEBUG / WRITING / COMPARE × LOW / MEDIUM / HIGH
- 异常时仍返回 `"AI generation failed: " + 错误信息`，保持 `PromptGeneratorController` 和前端现有行为

**前端状态**：`index.html` 中"AI Generate"按钮已激活，点击后弹出 confirm 确认弹窗（`"Generate a prompt using AI? This may take a few seconds."`），用户确认后调用 `GET /api/generator/prompt?source=ai`

---

## 五、REST API

### 5.1 POST /api/optimize
✅ 已完成并测试

**完整请求体结构**：
```json
{
  "prompt": "Hello! I was wondering if you could write a function...",
  "rules": {
    "fillerRemoval":        { "enabled": true,  "params": { "aggressiveness": 50 } },
    "taskAnalyzer":         { "enabled": true,  "params": {} },
    "semanticCompressor":   { "enabled": true,  "params": { "compressionLevel": 50 } },
    "structureMinimizer":   { "enabled": true,  "params": {} },
    "outputFormatDeduplicator": { "enabled": true, "params": {} },
    "lengthControl":        { "enabled": true,  "params": { "maxWords": 50 } },
    "formatControl":        { "enabled": true,  "params": {} }
  }
}
```
- `rules` 中 key 必须与各 Rule 的 `getRuleId()` 一致
- `params` 中未传入的字段使用各 Rule 内部默认值（`getIntParam(key, defaultValue)`）

**完整响应体结构**（HTTP 200）：
```json
{
  "steps": [
    {
      "ruleName": "Filler Removal",
      "ruleLevel": "Level 1",
      "inputText": "Hello! ...",
      "outputText": "Write a function...",
      "tokensBefore": 10,
      "tokensAfter": 8,
      "tokensSaved": 2,
      "changes": ["[aggressiveness=LOW] 删除强寒暄: 'Hello!'"],
      "status": "done"
    }
  ],
  "finalPrompt": "Write a function...",
  "tokenStats": {
    "original": 10,
    "final": 8,
    "compressionRate": 20.0,
    "byRule": {
      "Filler Removal": 2,
      "Task Analyzer": 0
    }
  }
}
```
- `status` 取值：`"done"` | `"skipped"` | `"error"`
- `tokenStats.final` 使用 `@JsonProperty("final")` 映射（因 `final` 是 Java 关键字）
- `byRule` 中 value 为 `Math.max(0, tokensSaved)`（负值记为 0）

**错误处理**：
- prompt 为 null 或空字符串 → HTTP 400，body：`{"error": "prompt must not be empty"}`

**实际测试用例**：
```
POST /api/optimize
Content-Type: application/json

{
  "prompt": "Hello! Write a Python function.",
  "rules": {
    "fillerRemoval": { "enabled": true, "params": { "aggressiveness": 20 } },
    "taskAnalyzer": { "enabled": false, "params": {} },
    "semanticCompressor": { "enabled": false, "params": {} },
    "structureMinimizer": { "enabled": false, "params": {} },
    "outputFormatDeduplicator": { "enabled": false, "params": {} },
    "lengthControl": { "enabled": false, "params": {} },
    "formatControl": { "enabled": false, "params": {} }
  }
}

期望响应（200）：
{
  "steps": [
    { "ruleName": "Filler Removal", "status": "done",
      "inputText": "Hello! Write a Python function.",
      "outputText": "Write a Python function.",
      "tokensBefore": 5, "tokensAfter": 4, "tokensSaved": 1,
      "changes": ["[aggressiveness=LOW] 删除强寒暄: 'Hello!'"] },
    { "ruleName": "Task Analyzer",    "status": "skipped", "tokensSaved": 0 },
    { "ruleName": "Semantic Compressor", "status": "skipped", "tokensSaved": 0 },
    { "ruleName": "Structure Minimizer", "status": "skipped", "tokensSaved": 0 },
    { "ruleName": "Length Control",   "status": "skipped", "tokensSaved": 0 },
    { "ruleName": "Format Control",   "status": "skipped", "tokensSaved": 0 }
  ],
  "finalPrompt": "Write a Python function.",
  "tokenStats": { "original": 5, "final": 4, "compressionRate": 20.0,
                  "byRule": { "Filler Removal": 1, ... } }
}
```

---

### 5.2 GET /api/generator/prompt
✅ 已完成并测试

**所有 query 参数**（`PromptGeneratorController.java`）：

| 参数 | 必填 | 默认值 | 合法值 |
|------|------|--------|--------|
| `type` | 是 | — | CODING, EXPLAIN, DEBUG, WRITING, COMPARE（大小写不敏感） |
| `verbosity` | 是 | — | LOW, MEDIUM, HIGH（大小写不敏感） |
| `source` | 否 | `template` | `template`, `ai` |

**响应体结构**（HTTP 200）：
```json
{
  "prompt":    "...",
  "taskType":  "CODING",
  "verbosity": "HIGH",
  "source":    "template"
}
```

**错误处理（HTTP 400）**：
- `type` 不合法：`{"error": "Invalid type 'xxx'. Valid values: CODING, EXPLAIN, ..."}`
- `verbosity` 不合法：`{"error": "Invalid verbosity 'xxx'. Valid values: LOW, MEDIUM, HIGH"}`
- `source` 不合法：`{"error": "Invalid source 'xxx'. Valid values: template, ai"}`

**错误处理（HTTP 500）**：模板查找结果为 null（理论上不会发生，因参数已校验）

---

### 5.3 GET /api/rules
✅ 已完成并测试

**响应体结构**（HTTP 200，返回 List）：
```json
[
  { "id": "fillerRemoval",      "name": "Filler Removal",       "level": "Level 1", "description": "Removes greetings, polite openers, mid-text fillers, and closing remarks" },
  { "id": "caseNormalizer",     "name": "Case Normalizer",      "level": "Level 1", "description": "Normalizes clearly all-uppercase prompts into sentence case" },
  { "id": "taskAnalyzer",       "name": "Task Analyzer",        "level": "Level 1", "description": "Classifies task type and complexity without modifying the prompt" },
  { "id": "semanticCompressor", "name": "Semantic Compressor",  "level": "Level 1", "description": "Replaces verbose phrases with concise equivalents" },
  { "id": "structureMinimizer", "name": "Structure Minimizer",  "level": "Level 1", "description": "Removes redundant whitespace and normalises text structure" },
  { "id": "duplicateSentenceRemover", "name": "Duplicate Sentence Remover", "level": "Level 1", "description": "Removes fully duplicated sentences from the prompt" },
  { "id": "duplicatePhraseReducer", "name": "Duplicate Phrase Reducer", "level": "Level 1", "description": "Removes consecutive duplicated words or short phrases" },
  { "id": "punctuationNormalizer", "name": "Punctuation Normalizer", "level": "Level 1", "description": "Removes repeated punctuation and normalises ellipses" },
  { "id": "numberNormalizer", "name": "Number Normalizer", "level": "Level 1", "description": "Converts written English numbers to Arabic numerals" },
  { "id": "outputFormatDeduplicator", "name": "Output Format Deduplicator", "level": "Level 2", "description": "Removes repeated output-format instructions while keeping the first one" },
  { "id": "constraintDeduplicator", "name": "Constraint Deduplicator", "level": "Level 2", "description": "Removes repeated output constraints while keeping the first one" },
  { "id": "instructionConflictDetector", "name": "Instruction Conflict Detector", "level": "Level 2", "description": "Detects potentially conflicting output instructions without modifying the prompt" },
  { "id": "sentenceBudget",    "name": "Sentence Budget",       "level": "Level 2", "description": "Limits prompt length by sentence count before word truncation" },
  { "id": "lengthControl",      "name": "Length Control",       "level": "Level 2", "description": "Truncates text that exceeds the max-words budget" },
  { "id": "formatControl",      "name": "Format Control",       "level": "Level 2", "description": "Converts verbose formatting instructions to compact symbols" }
]
```

**用途**：前端可用此接口动态渲染规则配置面板（当前前端硬编码了 16 条规则的 HTML，未实际调用此接口）

---

## 六、前端 UI

### 6.1 第 1 页：Input & Config
✅ 已完成并测试

**页面布局**：两栏布局（`page-two-col`），左栏为输入区，右栏为策略配置区

**Prompt Generator 面板**（左栏，`generator-card`）：
- Task Type 下拉：CODING / EXPLAIN / DEBUG / WRITING / COMPARE
- Verbosity 下拉：LOW / MEDIUM（默认选中）/ HIGH
- `⚡ Generate Template` 按钮：调用 `GET /api/generator/prompt?source=template`，成功后将 prompt 写入 textarea 并触发蓝色边框闪烁动画（800ms）；按钮 loading 状态显示 `"..."`；成功后 meta 区域显示 `"✓ Generated: TYPE · VERBOSITY · source"`
- `🤖 AI Generate` 按钮：可点击，调用 `GET /api/generator/prompt?source=ai`；点击前弹出浏览器原生 confirm 对话框（`"Generate a prompt using AI? This may take a few seconds."`），用户取消则不发起请求；loading 状态显示 `"🤖 Generating..."`

**输入框功能**：
- `textarea` 实时监听 `input` 事件
- 字数统计：`words word(s)`（如 `"3 words"` / `"1 word"`）
- 字符统计：`N character(s)`
- 两个计数器同步更新，同时同步 `state.prompt`

**策略选择面板**（右栏）：
- Level 1 块（蓝色标题 badge）：4 条规则
- Level 2 块（红色标题 badge）：6 条规则
- Toggle 开关：切换后调用 `toggleRule()`，禁用的规则卡片添加 `.disabled` CSS 类
- LOW/MID/HIGH 三档按钮：点击后当前档按钮添加 `.active` CSS 类，调用 `setTierParam()` 更新 `state.rules`；默认激活 MID（aggressiveness=50，compressionLevel=50）
- Length Control 的 Max Words：`<input type="number">` 默认值 50，range 10-500，实时更新 `state.rules.lengthControl.params.maxWords`
- `ℹ` 按钮：每条规则均有，调用 `showModal(ruleId)`

**Optimize 按钮**：
- 点击后校验 textarea 非空（空时边框变红 1.5s，显示错误文本）
- Loading 状态：按钮 disabled + innerHTML 变为 `<span class="spinner"></span>Optimizing...`
- 成功后：更新 nav 状态栏（`✓ Optimization complete · N tokens saved`），渲染 Page 2/3，跳转到 Page 2
- 失败后：`optimizeError` 区域显示 `Error: xxx`
- 完成后恢复按钮文本为 `Optimize →`

---

### 6.2 第 2 页：Pipeline 详情
✅ 已完成并测试

**Stats 统计栏**（上方 `stats-bar`，共 4 个 stat-card）：
- Original Tokens（黑色数字）
- Optimized Tokens（蓝色数字）
- Tokens Saved（绿色数字）
- Compression Rate（绿色数字，格式 `X.X%`）

**步骤卡片展示**（仅渲染 status ≠ "skipped" 的步骤）：
- 左侧色条：tokensSaved > 0 → 绿色（`bar-green`）；≤ 0 → 灰色（`bar-gray`）
- 步骤编号图标：tokensSaved > 0 → `✓`（绿色）；< 0 → `+`（警告色）；= 0 → `—`（中性色）
- Level badge：Level 1 → 蓝色；Level 2 → 红色
- Token pill 颜色逻辑：tokensSaved > 0 → 绿色（`−N tokens`）；< 0 → 红色（`+N tokens`）；= 0 → 灰色（`0 tokens`）
- 参数摘要文字（param text）：fillerRemoval 显示 `Aggressiveness: LOW/MID/HIGH`；semanticCompressor 显示 `Compression Level: LOW/MID/HIGH`；lengthControl 显示 `Max words: N`；其他规则无此行

**步骤详情三个 detail block**：
- 蓝色 `Parameter used` 块：说明当前参数档位的含义（有参数的规则才显示）
- 绿色 `Before / After` 块：展示 inputText 和 outputText，应用步骤级 before / after 高亮
- 黄色 `Changes made` 块：逐条显示 changes 列表，每条格式 `→ change_text`

**底部按钮**：`← Back`（返回 Page 1）、`View Final Result →`（前进 Page 3）

---

### 6.3 第 3 页：Token Analysis
✅ 已完成并测试

**Stats 统计栏**：同 Page 2

**Before/After 对比展示**（两列 compare-col）：
- 左列：Original Prompt（带 `Before` 红色 badge）+ 完整 original prompt 纯文本
- 右列：Optimized Prompt（带 `After` 绿色 badge）+ 完整 optimized prompt / finalPrompt 纯文本 + `Copy` 按钮
- 底部分别显示原始 token 数和最终 token 数（最终为绿色）
- 外层 Before / After 视觉样式保留，但正文内部不再生成 `diff-del` / `diff-add`

### Page 3 Token Analysis 展示策略

v1.6.0 起，Page 3 使用纯文本方式展示 Original Prompt 和 Optimized Prompt，不再在正文中显示红色删除线 / 绿色新增高亮。

原因：旧 diff 高亮在 quoted text、重复短语、局部短语替换、标点粘连等场景下容易产生误导，把大段未变化文本显示成删除或新增。Page 3 的定位是最终结果总结：token 统计、压缩率、最终 prompt 对比、Quality Check 入口。

Page 2 才是详细 pipeline audit trail：每个 rule 的 before / after、changes made、tokens saved 仍在步骤卡片中查看。未来可以重新设计更稳定的 visual diff，例如 phrase-level diff、quote-aware diff，或更接近 GitHub diff 的展示；当前版本为了避免误导，Page 3 暂时采用纯文本展示。

**Applied Rules chips**（`chipsRow`）：
- 按 RULE_ORDER 顺序渲染，skipped 的规则不显示
- tokensSaved > 0 → 绿色 chip（`${ruleName} −N`）
- tokensSaved < 0 → 红色 chip（`${ruleName} +N`）
- tokensSaved = 0 → 灰色 chip（`${ruleName} 0`）

**贡献度柱状图**（`chartCanvas`，Canvas 实现）：
- 横向条形图，每条规则一行
- 标签区宽 140px，数值区宽 48px，条形宽度按 tokensSaved 占最大值的比例计算
- 条形颜色：value ≥ 0 → 蓝色（`#1a73e8`）；< 0 → 红色（`#d93025`）
- 支持 `window.devicePixelRatio` 高分屏适配
- 窗口 resize 后 150ms 防抖重绘
- 数据为空时显示占位文字 `"No data yet."`

**Copy 按钮功能**：
- 优先使用 `navigator.clipboard.writeText()`
- 降级方案：创建临时 textarea + `document.execCommand('copy')`
- 复制成功后按钮文本变为 `✓ Copied!` 并添加 `.copied` CSS 类，2000ms 后恢复

**顶部操作区**：与 `Back to Pipeline`、`Start Over` 放在同一操作区，提供 `Run Quality Check →`，点击后进入 Page 4。

**底部按钮**：v1.5.7 已移除旧的 `Optimize Again` 和 `New Prompt` 入口，减少重复操作入口，Page 3 专注展示 Token Analysis。

---

### 6.4 全局
✅ 已完成并测试

**面包屑导航逻辑**（`updateCrumbs()`）：
- 当前页：圆点图标（`⬤`）+ `.active` CSS 类
- 已完成页：对号图标（`✓`）+ `.done` CSS 类（完成优化后 Page 1/2/3 均加入 `state.completedPages`）
- 未到达页：数字圆圈（`①②③`）

**页面切换规则**（`crumbClick(n)` / `goToPage(n)`）：
- 点击面包屑：只能跳转到当前页或已完成页（`state.completedPages.has(n)`）
- 前进只能通过 Optimize 按钮（跳转 Page 2）或"View Final Result →"按钮（跳转 Page 3）
- 后退可用"← Back"按钮
- 切换页面后自动滚动到顶部（`window.scrollTo(0, 0)`）

**状态管理**（`state` 对象，全局单例）：
- `state.prompt`：当前 textarea 内容
- `state.rules`：16 条规则的 enabled 和 params 配置；Sentence Budget 和 Length Control 保持注册和显示，但前端默认 disabled
- `state.result`：最近一次 optimize 的完整响应
- `state.currentPage`：当前页码（1/2/3/4）
- `state.completedPages`：已解锁的页码集合（Set）；Page 4 在点击 "Run Quality Check" 时写入

**ℹ 弹窗系统**（`showModal` / `closeModal`）：
- 所有 16 条规则均有 ℹ 按钮，均有对应的 `RULE_INFO` 条目
- 弹窗内容结构：What it does → Parameters（有参数的规则）→ Example（Before/After）→ Planned improvements
- 关闭方式：点击 `×` 按钮、点击遮罩层（`onclick="closeModal()"`）、按 `Escape` 键
- 打开时 `document.body.style.overflow = 'hidden'` 禁止背景滚动；关闭时恢复

---

## 七、质量对比（Quality Check）

### 7.1 POST /api/compare 接口
✅ 已完成并测试

**接口**：`QualityComparisonController.java`，`POST /api/compare`

**请求体**：
```json
{
  "originalPrompt":  "string",
  "optimizedPrompt": "string",
  "tokensBefore":    20,
  "tokensAfter":     12
}
```

**响应**：`QualityComparisonResult`（见 7.3）

---

### 7.2 回答生成（OpenAI gpt-4o-mini）
✅ 已完成并测试

**并行调用**：用 `CompletableFuture.supplyAsync` 同时向 OpenAI 发起两个请求，分别以 `originalPrompt` 和 `optimizedPrompt` 为用户输入，互不阻塞。

**System Prompt（回答生成）**：
> 你是一个直接回答问题的助手。用自然、流畅的语言回答，不要使用 markdown 格式，不要用代码块、标题、编号列表、加粗等格式符号。像和人对话一样，直接说清楚答案就好。

**模型**：`gpt-4o-mini`，接口：`https://api.openai.com/v1/chat/completions`

**OpenAI 调用实现**：通过构造函数注入 `OpenAiChatClient`，由统一 service 负责 API key 校验、HTTP 调用、request JSON 构造和 response JSON 解析。

**配置读取**：`openai.api.key` 通过 `${OPENAI_API_KEY:}` 读取，`openai.api.url` 和 `openai.model` 已配置化。

**并行生成**：`originalAnswer` 和 `optimizedAnswer` 仍通过 `CompletableFuture.supplyAsync` 并行生成，调用 `openAiChatClient.chat(..., 0.7)`。

---

### 7.3 三维度打分系统
✅ 已完成并测试

**打分维度**（原始和优化后各打一次，共6个分数）：

| 维度 | 说明 | 字段名（before/after） |
|------|------|-----------------------|
| 切题性（Relevance） | 回答是否直接回应了问题核心 | `relevanceScoreBefore` / `relevanceScoreAfter` |
| 信息密度（Density） | 有效信息量与总字数的比值，冗余多则扣分 | `densityScoreBefore` / `densityScoreAfter` |
| 表达清晰度（Clarity） | 逻辑是否清晰，是否容易理解 | `clarityScoreBefore` / `clarityScoreAfter` |

**评分标准（System Prompt 约束）**：
- 5分 = 合格，能回答问题但有明显不足
- 7分 = 良好，回答准确且基本完整
- 9分以上 = 优秀，必须有充分理由才能给
- 不因为"看起来很长很详细"给高分

**综合分计算**：
```java
originalScore  = Math.round((relevanceBefore + densityBefore + clarityBefore) / 3.0)
optimizedScore = Math.round((relevanceAfter  + densityAfter  + clarityAfter)  / 3.0)
```

**v1.6.1 robustness patch**：`QualityComparisonController` now validates request fields before casting, returns clear JSON errors for missing/invalid fields or missing `OPENAI_API_KEY`, and parses scoring JSON with Jackson `ObjectMapper` / `JsonNode` plus safe score clamping.

**v1.7.0 stability patch**：scoring 请求通过 `openAiChatClient.chat(system, userMsg, 0.0)` 执行，使用 `temperature = 0.0` 降低评分波动；`QualityComparisonResult` response shape 保持不变。

---

### 7.4 Token 效率比公式
✅ 已完成并测试

**公式**：
```
efficiencyBefore = originalScore  / tokensBefore
efficiencyAfter  = optimizedScore / tokensAfter
optimizationScore = (efficiencyAfter - efficiencyBefore) / efficiencyBefore × 100
```

**含义**：每个 token 产出的质量变化幅度（百分比）。正数表示同等 token 预算下，优化后 prompt 能换来更好的回答。

**精度**：`Math.round(... * 10000.0) / 100.0`，保留两位小数

**防除零**：`tokensBefore`、`tokensAfter`、`efficiencyBefore` 均有零值守卫

---

### 7.5 Verdict 四级判定
✅ 已完成并测试

| 阈值 | Verdict |
|------|---------|
| `optimizationScore >= 20` | 显著提升 |
| `optimizationScore >= 5`  | 轻微提升 |
| `optimizationScore >= -5` | 无明显变化 |
| `optimizationScore < -5`  | 优化后变差 |

---

### 7.6 AI 自然语言分析（naturalSummary）
✅ 已完成并测试

**要求**（打分 user prompt 中指定）：3-5句话，中文；具体说明三个维度的变化；举出具体例子；最后一句话总结是否值得优化；不用"总的来说"开头。

**前端展示**：蓝色左边框卡片（`.qc-ai-analysis`），位于两列回答区域和综合评估卡片之间

---

### 7.7 前端第四页：Quality Check
✅ 已完成并测试

**页面结构**（`page-4`）：

1. **两列回答对比**：左列原始 prompt 回答，右列优化后 prompt 回答；每列顶部显示 `#/10` 综合分 badge（绿/黄/红根据分数段）
2. **维度分数进度条**（每列底部）：切题性 / 信息密度 / 表达清晰度，每行 label + 进度条（高度 6px，圆角）+ 分数；颜色规则：`>=7` 绿 / `>=5` 黄 / `<5` 红
3. **AI 分析卡片**：蓝色左边框，浅蓝背景，展示 naturalSummary
4. **Token Efficiency Gain 综合卡片**：大字号显示 `optimizationScore`（正数绿色 `+XX.XX%`，负数红色，零灰色）+ verdict 色块（四色对应四级）+ token 节省百分比说明

**入口**：Page 3（Token Analysis）顶部操作区的 `Run Quality Check →` 按钮；点击后直接操作 DOM 跳转至 page-4，不经过 goToPage 导航守卫

---

## 八、待开发功能清单

### 优先级高

**OpenAI API 接入 — AI Generate 按钮**
- ✅ 已完成（v1.4.0）
- `AiPromptGenerator.generate()` 调用 OpenAI gpt-4o-mini，生成英文 prompt，覆盖 5 种任务类型 × 3 种 verbosity
- v1.7.0 起 AI prompt generation 通过 `OpenAiChatClient` 调用，不再直接维护 OpenAI HTTP / JSON helper；失败时仍保持 `"AI generation failed: ..."` 行为
- AI Generate 按钮已激活，含 confirm 确认弹窗（`"Generate a prompt using AI? This may take a few seconds."`）
- 详见 [4.2 AI 生成](#42-ai-生成aiprompteenerator)

### 优先级中

**真实 BPE Tokenizer**
- ✅ 已完成（v1.5.0）
- jtokkit 1.1.0（OpenAI tiktoken Java 移植），`o200k_base` 编码器，与 gpt-4o-mini 对齐
- 新增 `wordCount()` 供逻辑判断，`count()` 用于前端显示，双语义干净分离

**Level 3 上下文优化**
- 📋 待开发（`RuleRegistryConfig.java` 中已有注释占位）
- `ContextCompressorRule` — 历史裁剪
- `ConstraintNormalizerRule` — 约束规范化

**TaskAnalyzerRule ML 升级**
- 📋 待开发（来自 `TaskAnalyzerRule.java` 代码注释）
- 使用 BERT/DistilBERT 细粒度意图分类，替换关键词匹配
- 下游规则根据任务类型动态调整策略

**SemanticCompressorRule 语义检测升级**
- 📋 待开发（来自 `SemanticCompressorRule.java` 代码注释）
- 使用 sentence-transformers 检测任意释义对，不限于固定词表
- 支持共指消解（coreference）：将重复名词短语替换为代词

### 优先级低

- 📋 Level 4 系统级优化（`RuleRegistryConfig.java` 占位注释：`LLMRewriteRule`）
- 📋 Level 5 高级优化
- 📋 StructureMinimizerRule 升级：检测重复段落、冗余 Markdown 标题、空列表项
- 📋 FillerRemovalRule 升级：语义相似度检测、多语言支持、上下文感知模式
- 📋 LengthControlRule 升级：摘要替代截断、句子边界感知

---

## 九、Future / Advanced Rule Candidates

### Structured Prompt Compressor（结构化 Prompt 压缩器）

- 面向 structured prompts、prompt templates、system prompts、AI-generated prompts。
- 未来可能压缩明显的 section heading、模板套话和装饰性分隔线。
- 不适合作为普通自然语言 prompt 的默认规则。
- 第一版如未来实现，应保持 conservative、protected-text-aware，并默认关闭。
- 当前版本未实现，也不计入当前完成规则数量；v1.8.1 已实现规则为 16 条。

---

## 十、v1.7.0 验证说明

- `OpenAiChatClientTest`
- `AiPromptGeneratorTest`
- `QualityComparisonControllerTest`
- v1.6.2 focused regression tests 保持通过
- `git diff --check` exit code = 0；只有 LF/CRLF warning，没有 trailing whitespace / conflict marker 等实际格式错误
- 当前 shell 下标准 `mvn` 命令不可用，`.\mvnw.cmd -q test` 也无法直接启动；已通过本地 wrapper 缓存 Maven 执行测试通过

---

## 十一、Benchmark 评测能力与关键发现（v1.8.0）

### 11.1 离线评测 harness
✅ 已完成并测试

**实现位置：**
- `src/test/java/com/betterprompt/betterpromptbyandyy2/benchmark/`

**设计原则：**
- 使用 `@SpringBootTest + @Tag("benchmark")`，通过 Spring 上下文 autowire 生产环境的 `RuleEngine`。
- 把优化器当黑盒调用：读取 `benchmark/dataset/prompts.json`，逐条送入 `RuleEngine.optimize(...)`，收集 `OptimizationResult`。
- 只依赖公共 API 与 `RuleEngine`，不引用任何规则内部实现，也不改动 `src/main` 下任何代码。

**产出：**
- `benchmark/results/benchmark-results.json`：机器可读，结构为 `overall` / `byRule` / `perPrompt` 三层。
  - `overall`：`sampleCount`、`totalOriginalTokens`、`totalFinalTokens`、`totalTokensSaved`、`avgCompressionRate`、`medianCompressionRate`、`minCompressionRate`、`maxCompressionRate`、`avgTokensSavedPerPrompt`。
  - `byRule`：每条 rule 的 `totalTokensSaved`、`triggeredCount`、`avgTokensSavedWhenTriggered`。
  - `perPrompt`：每条样本的 `id`、`source`、`originalTokens`、`finalTokens`、`tokensSaved`、`compressionRate`、`byRule`。
- `benchmark/results/benchmark-report.md`：人类可读，包含摘要与逐条结果。

**运行方式：**
- 通过 `.\mvnw.cmd -Dtest=... -Dgroups=benchmark test` 触发。
- benchmark 生成物默认写入 `benchmark/results/`，在 `.gitignore` 中被排除。
- 前端 Page 5 依赖的静态副本 `src/main/resources/static/benchmark-results.json` 显式允许提交。

### 11.2 Page 5 Benchmark（前端只读视图）
✅ 已完成并测试

**页面结构：**
- 顶部三张大数字卡（`stats-bar.cols-3`）：Avg Compression Rate（%）、Total Tokens Saved、Sample Count。
- 中间横向条形图：使用与 Page 3 相同的原生 canvas 画法，按 `byRule.totalTokensSaved` 降序排序。
- 底部 per-prompt 明细表：列为 `id`、`originalTokens`、`finalTokens`、`tokensSaved`、`compressionRate`；`compressionRate < 0` 的行使用 `--danger` 变量高亮，直接复用 `style.css` 已有的警示色。

**数据通路：**
- 前端直接 `fetch('/benchmark-results.json', { cache: 'no-store' })`，无新增 controller。
- 静态副本不存在或 fetch 失败时，页面显示 "尚无评测结果，请先运行 benchmark" 友好提示，不白屏、不报错。

**导航：**
- 在现有面包屑加入 `⑤ Benchmark`；Page 5 是独立只读视图，始终可访问，不受 Page 1→4 顺序向导的约束。

**零侵入范围：**
- 只新增 `src/test/java/.../benchmark/` 下 harness 代码、`benchmark/` 目录下数据集与产物、以及 `index.html` / `app.js` / `style.css` 的增量修改。
- 未改动任何 `src/main/java` 下的 rule / engine / optimizer / model 代码。

### 11.3 关键发现：现有规则库为英文中心，对真实中文 prompt 无效

**评测结果：**

| 数据集 | 样本数 | avg compressionRate | totalTokensSaved | 触发规则数 |
|--------|--------|---------------------|------------------|------------|
| 英文压力样本（故意造来触发规则） | 4 | 22.1% | 28 | 5 / 15（Duplicate Sentence Remover / Filler Removal / Case Normalizer / Semantic Compressor / Duplicate Phrase Reducer） |
| 真实中文 prompt | 16 | 0.0% | 0 | 0 / 15 |

**根因分析：**
- filler / semantic compressor / format control / constraint / conflict 词表全部为英文。
- 句子切分规则使用 `.?!` 作为句末标点，而中文实际使用全角 `。？！`。
- `DuplicatePhraseReducerRule`、`LengthControlRule` 等多处分词依赖 `split("\\s+")`，而中文自然文本没有空格分词。

**结论：**
- 优化器在为它设计的英文输入上是有效的（平均压缩率约 22%）。
- 对真实中文输入几乎不工作（平均压缩率 0%，全部规则 `triggeredCount = 0`）。
- 这是"规则库覆盖问题"，不是"引擎架构问题"：`RuleEngine`、`RuleConfig`、`TokenCounter`、`ProtectedTextProcessor` 都不需要改动。

### 11.4 新方向：中英双语 prompt 优化器

- 项目定位从"英文 prompt 优化器"扩展为"中英双语 prompt 优化器"。
- 多语言支持从路线图低优先级项，提升为当前最高优先级。
- 实施策略：新建独立中文规则类（例如 `ChineseFillerRemovalRule`、后续可能的 `ChineseSemanticCompressorRule`），而不是改造现有英文规则类。
  - 保持每条规则的单一职责：英文 filler 和中文 filler 在词表、句子切分、分词方式上完全不同，塞进同一个类只会让规则变成大杂烩。
  - 保留"加规则只改 `RuleRegistryConfig`"的架构风格：新增中文规则不动任何现有 Java 文件、不动任何前端硬编码列表以外的逻辑。
- 第一步：先做中文版 Filler Removal，属于"换词表即可"类改动，风险最低；用它把中文样本的压缩率从 0 顶起来，作为双语能力的第一个可量化验证。

### 11.5 v1.8.0 验证说明
- 通过 `.\mvnw.cmd -Dtest=... -Dgroups=benchmark test` 使用本地 wrapper 缓存执行 harness 通过，产出 `benchmark-results.json` 与 `benchmark-report.md`。
- 浏览器打开 `http://localhost:8080` 后 Page 5 可正常渲染 4-sample 英文评测数据；`compressionRate = -2.6%` 的行确认标红。
- 静态副本不存在时可复现 "尚无评测结果，请先运行 benchmark" 提示，不白屏、不报错。
- 未改动 `src/main/java` 下任何文件；改动范围仅限 `src/test/`、`benchmark/`、`src/main/resources/static/`、四个 `.md`、`.gitignore`。

### 11.6 v1.8.1 更新：中文 Filler Removal 上线后的评测结果

**评测结果对比：**

| 数据集 | 样本数 | avg compressionRate | Chinese Filler Removal 触发次数 | 备注 |
|--------|--------|---------------------|-----------------------------|------|
| 真实中文 prompt（v1.8.0，中文规则上线前） | 16 | 0.0% | — | 16 条规则全部 `triggeredCount = 0` |
| 真实中文 prompt（v1.8.1，加入 `ChineseFillerRemovalRule` 后） | 16 | **3.6%** | 3 / 16 | 触发时平均省 5 token，单条最高压缩率 32.1% |
| 英文压力样本（v1.8.0，故意造来触发规则） | 4 | 22.1% | — | 保留作为对照参考 |

**关键理解：**
- 中文平均压缩率从 0.0% 首次顶到 3.6%，这是双语能力第一个可量化的验证点。
- 3/16 的触发率和 3.6% 的平均压缩率并不"低"，而是真实中文 prompt 的诚实数字：真实中文本身比英文简洁、客套少，不像英文压力样本那样堆叠 `Hello`、`I hope this helps`、`please let me know`。因此不能拿英文压力样本的 22.1% 去期待中文规则的表现。
- 中文优化天花板天然低于英文，靠"再加几条中文规则"堆到 20% 以上并不现实；后续中文规则的价值应该从"覆盖率提升"（触发次数）和"触发时省 token 数"两个维度衡量，而不是只看平均压缩率。

**过程中的工程教训（详见 DEVLOG 决策日志 2026/7/8）：**

- 新增规则时的"三点同步"清单：`RuleRegistryConfig` + 前端 `state.rules` + benchmark `DefaultRuleConfigs`。缺任意一点，评测数据都是错的。
- 本次首跑 benchmark 时，Chinese Filler Removal 的 `triggeredCount = 0`，一度以为规则失效；排查发现 `DefaultRuleConfigs.frontendDefaults()` 漏配，RuleEngine 直接把新规则当 skipped 跳过。补齐配置后 3/16 触发、avg 3.6%。

**下一步：**
- 扩大 benchmark 中文样本集，覆盖更多真实场景（编程问答、文档生成、debug 求助等）。
- 评估中文版 Semantic Compressor（词表：类似 `一直以来` → `一直`、`根据以上所述` → `据此` 等等价压缩短语）。
- 评估中文 Sentence 切分器（把 `.?!` 扩展为 `。？！`），让 `DuplicateSentenceRemoverRule`、`SentenceBudgetRule` 也能识别中文句子。
- 每加一条中文规则，用 benchmark 单独验证它把哪些样本的压缩率从多少顶到多少，避免"规则堆一起总体好像涨了"这种糊涂账。

### 11.7 v1.8.3 更新：按语言分组的评测体系

**数据集扩展（`benchmark/dataset/prompts.json`）：**
- 保留原 16 条 `real-zh` 真实中文 prompt 不动，追加 4 条 `stress-en` 英文合成压力样本：一条客套多的（filler）、一条全大写的（case）、一条重复句的（duplicate sentence）、一条重复格式要求的（output format dedup）。
- 通过 `source` 字段区分样本来源。分组按 `source` 语言后缀映射：`real-zh → zh`、`stress-en → en`，将来的 `real-en` 真实英文组会自然并入 `en`。

**Harness 分组聚合（`BenchmarkHarness.java`）：**
- 新增 `aggregateGroups` + `groupIdFor` / `labelFor` + `GroupResult` record，对同一批 per-prompt 结果按语言分组后，在每组内部复用原有的 `aggregateOverall` / `aggregateByRule`。
- `benchmark-results.json` 从"单层 overall / byRule / perPrompt"升级为分组结构：
  - `groups`：数组，每个元素含 `groupId`（zh / en）、`label`、`sampleCount`、`overall`、`byRule`、`perPrompt`；组内三层字段结构与旧版完全一致，只是作用范围收窄到该组。
  - `totalOverall`：全量合计，单独字段，不与分组混淆。
- `benchmark-report.md` 同步按组各出一节（每组一张 overall 总表 + 一张规则贡献表），末尾附 "Total (all groups)" 一节。
- 零侵入：未改动任何 rule / engine / optimizer / model，也未改 `DefaultRuleConfigs.frontendDefaults()` 的规则配置内容——分组是对同一批评测结果的后处理聚合，不影响 16 条规则的执行与统计。

**Page 5 分组展示（`index.html` / `app.js` / `style.css`）：**
- 把原固定的单套统计卡 / 图 / 表替换为 JS 按 `groups` 渲染的 `#bmGroups` 容器；每组一个板块，含独立三张统计卡、独立 canvas 规则贡献图（`bmChart-{groupId}`，id 唯一、resize 各自独立重绘）、可折叠 per-prompt 明细表。
- 英文合成组标题旁强制显示显著说明："合成样本，用于验证规则触发，不代表真实场景表现"。
- per-prompt 明细表呈现优化（两组通用）：默认按 `compressionRate` 降序（有变化的行排前面）；`compressionRate == 0` 的行整行弱化为浅灰文字；负值保留红色警示；表格默认收起、点击标题展开 / 收起，减少页面长度。
- 兼容降级：`normalizeBenchmarkGroups` 检测到旧的非分组 JSON（根层直接是 overall / byRule / perPrompt）时，包成单个匿名组渲染，不报错、不白屏；空 / 异常数据仍走 "尚无评测结果" 提示。

**方法论（本次最该强调的）：**
- 真实数据（real-zh）与合成压力样本（stress-en）严格分开统计、分开展示、分开解读。真实组回答"优化器在真实输入上是否有效"；合成组只回答"规则触发行为是否正确"，是给规则做的触发级健全性验证，不是真实场景表现。
- 两组数字绝不混合报告；合成组在 UI 上强制标注，避免虚高数字误导。
- 当前分组结果：中文真实组 **3.6%**（诚实基线），英文合成组 **38.0%**（仅验证用途）。38.0% 只说明这 4 条压力样本确实把对应规则打着了，不能被读成"优化器有 38% 的效果"；混在一起平均就是循环论证（用"我构造了能触发规则的输入"去证明"优化器有效"）。

**改动范围：**
- 只改动 `benchmark/dataset/prompts.json`、`src/test/.../benchmark/BenchmarkHarness.java`、前端 `index.html` / `app.js` / `style.css`。
- 未改动任何 optimizer 规则类、`RuleEngine`、model 类，以及 `DefaultRuleConfigs` 的规则配置内容。

---

*最后更新：2026/7/8 · 维护人：Andy*
