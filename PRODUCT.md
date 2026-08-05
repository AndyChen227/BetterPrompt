# BetterPrompt 功能文档

**第一阶段（Level 1）** 处理输入本身的内容，删除和替换无用的词句；**第二阶段（Level 2）** 控制输出的结构和长度，约束 prompt 的格式和体积。

当前版本：v1.9.1。

v1.7.0 稳定性更新：本版本未新增用户侧页面或规则，主要将 OpenAI 调用统一到 `OpenAiChatClient`，提升 AI Prompt Generator 和 Quality Check 的可维护性，并通过 `temperature=0` 的评分请求提升 Quality Check 稳定性。已通过本地验证。

v1.8.0 新增评测能力：新增离线评测 harness（`@SpringBootTest + @Tag("benchmark")`），autowire 真实 `RuleEngine` 把优化器当黑盒批量跑数据集，产出 `benchmark-results.json` 与 `benchmark-report.md`；前端新增只读 Page 5 "Benchmark"，展示 overall / byRule / perPrompt 三层数据，负压缩率标红。本版本零侵入，未改动任何 rule / engine / optimizer / model 代码。评测同时得出关键发现：现有规则库为英文中心，对真实中文 prompt 平均压缩率 0.0%；因此项目定位正式扩展为"中英双语 prompt 优化器"，多语言支持由低优先级升为当前最高优先级，第一步先做中文版 Filler Removal。

v1.8.1 双语支持第一步落地：新增 Chinese Filler Removal（Level 1，独立规则类，不改造现有英文 Filler Removal）。规则入口做语言门控——检测 `一-鿿` 汉字，纯英文输入自动 no-op，不干扰英文链路；含中文时按 aggressiveness 三档累积清理：LOW 删独立中文客套（自谦"我是一个愚蠢的学生"、独立开场"我有一个问题"、结尾谢意"谢谢/多谢/辛苦了"），MID 加句首礼貌前缀（请/麻烦/劳驾/帮我），HIGH 加"你可以X吗"这类礼貌包裹壳拆解（默认不开）。设"绝对不删清单"（我不会、不要给我答案、我学的是java、提示我一下 等），命中即放弃删除，宁可漏删不误伤。复用共享 `ProtectedTextProcessor`，fenced code / inline code / quoted text 不受影响。benchmark 16 条真实中文 prompt 平均压缩率从 v1.8.0 的 **0.0% 提升到 3.6%**，Chinese Filler Removal 在 3/16 条上触发，触发时平均省 5 token，单条最高压缩率 32.1%。这是真实中文 prompt 上的诚实数字（未使用自造压力样本）；对比 v1.8.0 记录的英文压力样本 22.1%，可以看出真实中文本身就比英文简洁、客套少，中文优化天花板天然低于英文。双语能力从"路线图第一优先级"进入"第一步已上线"。

v1.8.3 将评测体系升级为"按语言分组"。数据集扩展为 16 条 `real-zh` 真实中文 prompt + 4 条 `stress-en` 英文合成压力样本（一条客套多、一条全大写、一条重复句、一条重复格式要求），通过 `source` 字段区分，按 `source` 前缀映射分组（`real-zh → zh`、`stress-en → en`，预留将来的 `real-en` 真实英文组）。评测 harness 输出升级为 `groups` 分组结构，每组独立 overall / byRule / perPrompt，全量合计单独放 `totalOverall`；Page 5 升级为分组展示，每组独立统计卡 / 规则贡献图 / 可折叠明细表，英文合成组标题旁强制标注"合成样本，用于验证规则触发，不代表真实场景表现"。方法论上真实数据与合成压力样本严格分开统计、展示、解读，两组数字绝不混合报告——真实组回答"优化器在真实输入上是否有效"，合成组只回答"规则触发行为是否正确"。当前分组结果：中文真实组 **3.6%**（诚实基线），英文合成组 **38.0%**（仅规则触发验证用途，不代表真实效果）。本版本只增强既有 Benchmark 模块的聚合与展示口径，未新增用户侧规则，也未改动任何 rule / engine / model / `DefaultRuleConfigs` 规则配置。

v1.9.0 抽取共享分句层：新增 `SentenceSplitter`（`optimizer/util/`，与 `ProtectedTextProcessor` 同级的 utility layer，不是 pipeline rule，无前端规则卡片），消除 5 处逐字重复的内联分句正则 `[^.!?]+[.!?]?`，终止符集合从 ASCII `.!?` 扩展到 `.!?。！？；`，让 Duplicate Sentence Remover、Constraint Deduplicator、Output Format Deduplicator、Instruction Conflict Detector、Sentence Budget 五条规则一次性获得中文分句能力：前三条中文场景从"整段算 1 句、规则完全 no-op"变为可正常去重，Instruction Conflict Detector 冲突判定结果不变但命中引文从整段收敛到精确句子（detect-only 性质经测试显式验证未破坏），Sentence Budget 中文从"永不触发截断"到真正生效、并收敛了类内第二套 ASCII-only 终止符判定使中英省略号形态一致。过程中发现并修复两个"切分不守恒"回归——全角终止符被静默丢弃（确立无损不变量 `String.join("", split(text)).equals(text)`）、U+3000 全角空格被复制一份（根因是 `String.trim()` 与 `Character.isWhitespace()` 对空白定义不一致，新增 `isBoundaryWhitespace` 作为唯一定义并为 `splitTrimmed` 确立 C1 无残留 / C2 只削不改两条契约），两处均做变异验证确认测试真的在守着。新增 `SentenceSplitterTest`（20）与 `SentenceBudgetRuleTest`（11，补上又一条零覆盖规则），总测试数 92 → 123 全绿。本版本未新增用户侧规则、未改 engine / model / 前端 / 注册顺序，各规则的英文 pattern 词表一个词也未加——分句是中文支持的必要条件而非充分条件，纯中文输入召回率目前仍为 0，这是下一版主攻的最大缺口。

v1.9.1 是纯正确性修复版本，修复三类"ASCII-only 定义泄漏到中文路径"的缺陷，不新增用户侧规则与页面。（一）受保护文本的引号判定改为按"开闭符号是否同形"分类：A 类无歧义引号对（`「」` `『』` `《》` `“”`）开闭符号本身不同，完全跳过边界检查；B 类同形引号（`"` `'`）保留边界启发式，把白名单扩展到 CJK 汉字 / CJK 标点 / 全角字符；`‘’` 因 `’` 在英文中兼任撇号（don't / isn't）作为例外留在 B 类。修复前的实测失效范围是：`「」` `『』` `《》` 完全不被识别，`“”` 在闭引号后跟全角标点或汉字时保护失败，只有闭引号后跟 ASCII 标点或位于字符串结尾时才正常。（二）A 类采用就近配对而非首个配对——首个配对会让一个漏打的开符号与远处的闭符号配上，中间整段被当作受保护区，一个漏打的符号使后文全部免疫规则，属于静默失效。（三）`SentenceSplitter` 新增 `WHITESPACE = "\p{javaWhitespace}"` 与 `TERMINATOR_CLASS` 两个公开常量，接入 5 处语言无关的归一化点和 `ChineseFillerRemovalRule` 的全部正则，把 v1.9.0 建立的"唯一定义"原则从谓词层覆盖到正则层；`TokenCounter.wordCount` / `LengthControlRule` / `DuplicatePhraseReducerRule` 的 `split("\\s+")` 明确不改（需要分词器，属未来版本）。总测试数 123 → 135，新增 12 条中有 10 条在写完时是红的。评测方面：`real-zh` 数据集由 16 条扩到 20 条，Total tokens saved 15 → 25、Avg 3.6% → 4.3%，`stress-en` 四项指标（27 token / 38.0% / 38.2% / 55.6%）逐位不变。但经 A/B 实验（退回旧代码 + `mvnw clean test` 强制全量重编）证实，**本次代码修复对 benchmark 的贡献精确为 0**，提升全部来自新增 4 条样本自带的礼貌前缀。这个 0 同时说明改动未破坏任何既有行为（零损失）与当前数据集测不出本次修复（零收益）——20 条样本中中文引号保护路径与终止符去重路径一次都未触发。

## 输入优化 — 删掉 prompt 里没用的词和句子

| 功能名称 | 英文名称 | 功能说明 | 类型 | 阶段 | 完成情况 |
|---------|---------|---------|------|------|---------|
| 填充语删除 | Filler Removal | 删除 prompt 中的社交性填充语：开头问候语、礼貌开头、中间 filler 词、结尾客套话，可按力度档位（LOW/MID/HIGH）控制清理范围；已接入 `ProtectedTextProcessor` 保护 code / inline code / quoted text | 输入优化 | 第一阶段 | 已完成，语料库待升级 |
| 中文填充语删除 | Chinese Filler Removal | 删除中文 prompt 中的社交客套：自谦（我是一个愚蠢的学生）、独立开场（我有一个问题）、结尾谢意（谢谢/多谢/辛苦了）为 LOW；MID 加句首礼貌前缀（请/麻烦/劳驾/帮我）；HIGH 加"你可以X吗"礼貌包裹壳拆解，保留中间真实请求。规则入口做语言门控，纯英文输入自动 no-op；共享 `ProtectedTextProcessor` 保护 code / inline code / quoted text；设"绝对不删清单"避开含语义/指令意图的表达（我不会、不要给我答案、我学的是java 等） | 输入优化 | 第一阶段 | 已完成，中文语料库待扩展 |
| 任务识别 | Task Analyzer | 自动判断这个 prompt 是在问什么类型的问题 | 输入优化 | 第一阶段 | 待升级 |
| 啰嗦文字替换 | Semantic Compressor | 把常见的冗长表述转换成更简短的表达 | 输入优化 | 第一阶段 | 待升级 |
| 空白清理 | Structure Minimizer | 删除多余的空行和空格 | 输入优化 | 第一阶段 | 已完成 |
| 标点规范化 | Punctuation Normalizer | 删除重复标点符号，例如 "!!!" → "!"，规范省略号用法 | 输入优化 | 第一阶段 | 已完成 |
| 数字标准化 | Number Normalizer | 把英文数字和百分比表达转换成阿拉伯数字，例如 "two hundred" → "200" | 输入优化 | 第一阶段 | 已完成 |
| 大小写规范化 | Case Normalizer | 保守修复明显全大写 prompt，使文本更稳定、更易读 | 输入优化 | 第一阶段 | 已完成 |
| 重复句删除 | Duplicate Sentence Remover | 删除 prompt 中重复出现的完整句子，减少重复表达造成的 token 浪费；v1.9.0 起分句走共享 `SentenceSplitter`，中文重复句从完全无法识别（整段算 1 句、直接短路返回）到可以去重 | 输入优化 | 第一阶段 | 已完成，v1.9.0 起支持中文分句 |
| 重复短语压缩 | Duplicate Phrase Reducer | 删除同一句内部重复出现的词组或短语 | 输入优化 | 第一阶段 | 已完成 |
| 代码块保护 | Code Block Protector | 通过共享 `ProtectedTextProcessor` 保护 Markdown fenced code blocks、inline code，并与 quoted text protection 共用同一安全层，避免高风险 Level 1 文本转换规则和相关 Level 2 规则误改或误判受保护内容 | 输入优化 | 第一阶段 | 部分完成 |
| 引用文本保护 | Quoted Text Protection | 保护用户明确引用的文本，避免 quoted examples、source sentences、quoted phrases 在优化过程中被误改；当前由 `ProtectedTextProcessor` 提供，不作为独立 rule card 展示；v1.9.1 起引号按"开闭符号是否同形"分 A/B 两类，A 类（`「」` `『』` `《》` `“”`）跳过边界检查并就近配对，B 类（`"` `'`）边界白名单扩展到 CJK 汉字 / CJK 标点 / 全角字符 | 输入优化 / 安全保护 | 第一阶段 | 部分完成：英文直/弯引号与中文引号 `「」` `『』` `《》` 均已覆盖（v1.9.1 修复）；JSON-like blocks / Markdown tables 仍待支持 |

> 当前实现说明：代码块保护和引用文本保护都不是单独的前端规则卡片，也不是独立 pipeline rule；它们由 `ProtectedTextProcessor` 作为共享 utility layer 提供。目前已覆盖 Markdown fenced code blocks、inline code、quoted text（double quotes、single quotes、curly quotes，以及 v1.9.1 起的中文引号 `「」` `『』` `《》`），并接入 Case / Structure / Duplicate Sentence / Duplicate Phrase / Punctuation / Number / Semantic 七个高风险 Level 1 文本转换规则，以及 Level 2 的 `FormatControlRule`、`ConstraintDeduplicatorRule` 和 `InstructionConflictDetectorRule`。protected regions 保持 byte-for-byte unchanged，普通文本仍可优化。中文引号盲区已在 v1.9.1 修复（分类依据是符号本身有无歧义，与语言无关，见 DEVLOG 决策日志 2026/8/5）。已知遗留：A 类引号扫描器是线性的、不认嵌套，`「外「内」外」` 会按就近配对保护 `「内」`；JSON-like blocks outside fenced code、Markdown tables 和自定义 delimiter 仍属于后续升级范围。

> 分句层说明（v1.9.0）：`SentenceSplitter` 与 `ProtectedTextProcessor` 一样，是共享 utility layer 而非 pipeline rule，同样不作为前端规则卡片展示。前者决定"句子在哪结束"，后者决定"哪些区间不许动"，都是多条规则的公共依赖。当前接入 5 条规则：Duplicate Sentence Remover、Constraint Deduplicator、Output Format Deduplicator、Instruction Conflict Detector、Sentence Budget。v1.9.1 补充：`SentenceSplitter` 另导出 `WHITESPACE = "\p{javaWhitespace}"` 与 `TERMINATOR_CLASS` 两个正则层常量，与谓词 `isBoundaryWhitespace` / `isTerminator` 是同一定义的两种写法，供各规则的归一化正则直接引用，避免正则层与谓词层对"空白"和"终止符"各写一套而分叉。

## 结构控制 — 控制 prompt 整体的长度和格式

Protected text note: `FillerRemovalRule` is now also connected to the shared `ProtectedTextProcessor` safety layer, so Markdown fenced code blocks, inline code, and quoted text are protected from filler removal.

| 功能名称 | 英文名称 | 功能说明 | 类型 | 阶段 | 完成情况 |
|---------|---------|---------|------|------|---------|
| 长度限制 | Length Control | 超过设定字数上限时作为最终兜底规则自动截断 | 结构控制 | 第二阶段 | 已完成，但默认关闭 |
| 格式压缩 | Format Control | 把格式指令换成更短的符号表示，并通过 `ProtectedTextProcessor` 避免误改 fenced code blocks、inline code 和 quoted text | 结构控制 | 第二阶段 | 部分完成 |
| 句子数量限制 | Sentence Budget | 按最大句子数限制 prompt 长度，超过设定句数时自动截断；v1.9.0 起分句与"是否已收尾"两处判定都走共享 `SentenceSplitter`，中文从"整段算 1 句、永不触发截断"到真正生效，截断后的省略号形态中英一致 | 结构控制 | 第二阶段 | 已完成，v1.9.0 起支持中文分句；默认关闭 |
| 输出格式去重 | Output Format Deduplicator | 去除重复的输出格式要求，例如重复的列表、表格、JSON、Markdown 或代码块格式要求，保留每种格式第一次出现的要求；v1.9.0 起分句走共享 `SentenceSplitter`，中文格式指令从完全 no-op 到可去重 | 结构控制 | 第二阶段 | 已完成分句层中文化；`FORMAT_PATTERNS` 仍为英文词表，纯中文召回率为 0 |
| 输出约束去重 | Constraint Deduplicator | 删除语义重复的输出约束，例如简洁、详细、一步步、简单易懂、例子要求；每类约束保留第一次出现的句子，删除后续重复项；v1.9.0 起分句走共享 `SentenceSplitter`，中文约束从整段算 1 句到正确分句去重 | 结构控制 | 第二阶段 | 已完成分句层中文化；`CONSTRAINT_PATTERNS` 仍为英文词表，纯中文召回率为 0 |
| 指令冲突检测 | Instruction Conflict Detector | 检测互相冲突的输出要求，例如简洁 vs 详细、单句回答 vs 分步骤解释、JSON vs Markdown；当前版本只检测并提示，不自动修改 prompt；v1.9.0 起分句走共享 `SentenceSplitter`，冲突判定结果不变、变的是证据质量（命中引文从整段收敛到精确句子），detect-only 性质经测试显式验证未破坏 | 结构控制 | 第二阶段 | 部分完成；分句层已中文化，`INSTRUCTION_PATTERNS` 仍为英文词表 |

Sentence Budget and Length Control are powerful but destructive hard truncation tools, so they are now default-disabled and intended for manual use. They remain implemented, registered, and visible in the UI; their backend logic is still simple hard truncation and is not yet protected-text-aware.

当前 detector 已经能识别三类 conflict pairs：`CONCISE` vs `DETAILED`、`ONE_SENTENCE` vs `STEP_BY_STEP`、`JSON` vs `MARKDOWN`。它和 Constraint Deduplicator 的关系是：ConstraintDeduplicatorRule 先清理重复约束，InstructionConflictDetectorRule 再检测剩余约束之间的潜在冲突。当前没有自动 resolver，避免误改用户意图。

### 本地规则语料库优先策略

BetterPrompt 的核心价值是减少 token 使用，因此核心优化规则应尽量避免为了优化而额外调用 LLM API。项目未来优先通过本地语料库、pattern library、phrase-pair library 来扩大覆盖面，而不是把 filler、compression、constraint 或 conflict 判断交给外部模型。

这个方向可以降低额外 API 成本，增强规则可解释性，提高单元测试稳定性，也方便在 GitHub 中展示算法和工程能力。未来可逐步扩充 filler phrases、polite openers、closing remarks、verbose-to-concise phrase pairs、constraint expressions、conflict patterns、format instruction patterns，并评估将部分规则表外部化为 JSON / YAML 配置文件。

## Page 3 Token Analysis 展示策略

Page 3 现在采用纯文本方式对比显示 Original Prompt 和 Optimized Prompt，不再显示正文级红色删除线 / 绿色新增高亮。Original Prompt 仍保留 Before 标签和淡红色外框，Optimized Prompt 仍保留 After 标签和淡绿色外框，但正文内部只显示普通文本。

这样可以避免 quote protection、重复短语、局部短语替换、标点粘连等场景下的视觉误导。Page 2 继续承担详细 rule-level 解释和变化审计：每个 rule 的 before / after、changes made、tokens saved 仍可逐步查看。Page 3 聚焦最终 token 统计、压缩率、最终 prompt 对比和 Quality Check 入口。

## 评测能力 — 用离线 benchmark 量化优化器效果

| 功能名称 | 英文名称 | 功能说明 | 类型 | 阶段 | 完成情况 |
|---------|---------|---------|------|------|---------|
| 离线评测 harness | Benchmark Harness | 通过 `@SpringBootTest + @Tag("benchmark")` autowire 真实 `RuleEngine`，把优化器当黑盒批量跑 `benchmark/dataset/prompts.json`，产出 overall / byRule / perPrompt 三层评测数据 | 评测能力 | v1.8.0 | 已完成 |
| Page 5 Benchmark 视图 | Page 5 Benchmark | 前端只读页面，展示评测结果：顶部三张卡（平均压缩率 / 总节省 tokens / 样本数）+ 按规则贡献排序的横向条形图 + per-prompt 明细表，负压缩率行标红 | 评测能力 | v1.8.0 | 已完成 |

关键发现（v1.8.0）：4 条英文压力样本平均压缩率约 22.1%，16 条真实中文 prompt 平均压缩率 0.0%、总节省 0 token，15 条规则全部 `triggeredCount = 0`。根因是现有规则库为英文中心：filler / semantic / format 词表是英文；句子切分用 `.?!` 而中文使用 `。？！`；多处分词依赖 `split("\\s+")` 而中文无空格。因此项目定位从"英文 prompt 优化器"扩展为"中英双语 prompt 优化器"，多语言支持从路线图低优先级项提升为当前最高优先级。实施策略是新建独立中文规则类（例如 `ChineseFillerRemovalRule`），不改造现有英文规则类，保持单一职责和"加规则只改 `RuleRegistryConfig`"的架构风格；第一步先做中文版 Filler Removal 作为可量化验证。

按语言分组升级（v1.8.3）：数据集扩展为 16 条 `real-zh` 真实中文 prompt + 4 条 `stress-en` 英文合成压力样本，按 `source` 前缀映射分组（`real-zh → zh`、`stress-en → en`，预留将来的 `real-en`）。评测 harness 输出升级为 `groups` 分组结构（每组独立 overall / byRule / perPrompt），全量合计单独放 `totalOverall`，报告同步分组；Page 5 升级为分组展示，每组独立统计卡、规则贡献图和可折叠 per-prompt 明细表（默认按压缩率降序、零变化行弱化、负值标红、默认折叠），并兼容旧版非分组 JSON 降级为单组渲染。方法论上真实数据与合成压力样本严格分开统计、分开展示、分开解读，两组数字绝不混合报告：真实组回答"优化器在真实输入上是否有效"，合成组只回答"规则触发行为是否正确"，因此英文合成组在 UI 上强制标注"合成样本，用于验证规则触发，不代表真实场景表现"。当前分组结果：中文真实组 3.6%（诚实基线），英文合成组 38.0%（仅规则触发验证用途，混在一起平均就成了循环论证）。本次未改动任何 rule / engine / model / `DefaultRuleConfigs` 规则配置，分组只是对同一批评测结果的后处理聚合。

## 后续升级路线图

| 模块 | 当前状态 | 下一步升级方向 |
|------|----------|----------------|
| Filler Removal | 固定规则 + protected text safety | 大规模本地 filler corpus |
| Case Normalizer | 基础全大写修复 | 专有名词 / 缩写保护 |
| Task Analyzer | 关键词分类 | 更大本地关键词库 + 多标签分类 |
| Semantic Compressor | 固定 phrase table | 大规模 verbose-to-concise phrase pairs |
| Structure Minimizer | 空白清理 | Markdown 结构清理 |
| Duplicate Sentence Remover | 完全重复，v1.9.0 起支持中文分句 | 近似重复句检测 |
| Duplicate Phrase Reducer | 短连续重复 | 更长短语 + 强调表达保护 |
| Punctuation Normalizer | 英文标点 | 中文标点 + 混合标点 |
| Number Normalizer | 整数 / 百分比 | 序数词 / 小数 / 范围表达 |
| Output Format Deduplicator | 固定格式 pattern，v1.9.0 起支持中文分句但 `FORMAT_PATTERNS` 仍为英文 | 格式 pattern 中英双语化（当前最大缺口）+ 更多格式类型和 paraphrase |
| Constraint Deduplicator | 固定 patterns，v1.9.0 起支持中文分句但 `CONSTRAINT_PATTERNS` 仍为英文 | 约束 pattern 中英双语化（当前最大缺口）+ 本地 constraint expression corpus |
| Instruction Conflict Detector | detect-only，v1.9.0 起证据精确到句但 `INSTRUCTION_PATTERNS` 仍为英文 | 冲突 pattern 中英双语化 + severity scoring + suggestion-only resolver |
| Sentence Budget | 保留前 N 句，v1.9.0 起中文真正生效，默认关闭 | protected-text-aware + importance-aware sentence selection |
| Sentence Splitter（共享 utility） | v1.9.0 上线，终止符 `.!?。！？；`，5 条规则接入，守恒不变量 + splitTrimmed 两条契约；v1.9.1 增加 `WHITESPACE` / `TERMINATOR_CLASS` 两个正则层常量并接入 5 处归一化点 + `ChineseFillerRemovalRule` 全部正则 | 英文缩写（e.g. / Dr. / U.S.）与小数点防误切、省略号与换行作为软分句边界；中文句子之间仍用半角空格拼接（`String.join(" ", ...)`），需改为不加空格 |
| Length Control | hard truncate，默认关闭 | protected-text-aware + importance-aware trimming |
| Format Control | fixed replacements | implicit format intent + no-markdown/no-code detection |
| Protected Text Safety Layer | code block / inline code / quoted text；v1.9.1 起中文引号 `「」` `『』` `《》` 已覆盖（A/B 分类 + 就近配对） | 嵌套引号（当前 A 类扫描器线性、不认嵌套）+ JSON-like blocks / Markdown tables |
| Structured Prompt Compressor | Future / Advanced Rule | 未来评估是否作为高级可选规则，用于压缩结构化 prompt 的 section heading 和模板套话 |
| Optional visual diff redesign | Page 3 当前纯文本最终对比 | 未来可重新设计更稳定的 quote-aware diff |
| OpenAI client / Quality Check stability | v1.7.0 已完成统一调用层 | 后续可继续做 Quality Check evaluation refinement |
| Benchmark harness / Page 5 | v1.8.0 已完成离线 harness 与只读 Page 5；v1.8.3 升级为按语言分组（real-zh / stress-en，预留 real-en），harness 输出 `groups` 结构，Page 5 分组展示且英文合成组强制标注"合成样本，不代表真实场景表现"；v1.9.1 real-zh 扩至 20 条 | 当前 20 条样本对中文引号保护与中文终止符去重的触发次数均为 0，v1.9.1 的修复在数据集上完全测不出来——需要更有针对性的样本，或等中文 pattern 表落地后一并评估 |
| 中英双语支持（当前最高优先级） | v1.9.1 修复三类 ASCII-only 定义泄漏（中文引号保护 / 就近配对 / 正则层空白与终止符常量），benchmark 贡献经 A/B 实验实测为 0——零损失也零收益；v1.8.1 已迈出第一步：`ChineseFillerRemovalRule` 上线，benchmark 16 条真实中文 prompt 平均压缩率从 0.0% 提升到 3.6%（3/16 触发，触发时平均省 5 token，单条最高 32.1%）；v1.8.3 起 benchmark 按语言分组，中文真实组 3.6% 作为诚实基线单独追踪，与英文合成组（38.0%，仅触发验证）严格分开 | v1.9.0 已完成中文 Sentence 切分器（共享 `SentenceSplitter`，终止符扩展为 `.!?。！？；`，5 条规则接入）；下一步把各规则的 `FORMAT_PATTERNS` / `CONSTRAINT_PATTERNS` / `INSTRUCTION_PATTERNS` 扩为中英双语——这是分句打通之后最大的剩余缺口，纯中文输入召回率当前仍为 0；再继续中文 Semantic Compressor、扩大 benchmark 中文样本集 |

Structured Prompt Compressor 不属于普通自然语言 prompt 的默认优化流程，后续作为 advanced rule 单独评估。
