<p align="right"><a href="README.md"><img src="../../../../../../../../docs/assets/lang-zh.svg" alt="中文 · Switch to English" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../../../../../../../README.zh.md) › [💻 源代码](../../../../../../../README.zh.md) › [☕ Java 代码](../../README.zh.md) › [🧹 optimizer](../README.zh.md) › level2</sub>

# 2️⃣ 第二级：整理对回答的要求

这些规则处理“用列表回答”“简短一点”这类句子。它们在第一级之后按下面的顺序执行。真实例子见[十六条规则](../../../../../../../../docs/rules.zh.md)。

| | 文件 | 做什么 | 初始状态 |
| :-: | --- | --- | :-: |
| 📋 | `OutputFormatDeduplicatorRule` | 同一种格式只保留第一次要求 | 开 |
| 📏 | `ConstraintDeduplicatorRule` | 同一类要求只保留第一次 | 开 |
| ⚠️ | `InstructionConflictDetectorRule` | 提醒互相矛盾的要求，不改文字 | 开 |
| ✂️ | `SentenceBudgetRule` | 只保留前几句 | 关 |
| ✂️ | `LengthControlRule` | 只保留前几个词 | 关 |
| 🔣 | `FormatControlRule` | 把格式名称换成符号 | 开 |

🚧 这些规则目前只认识英文说法。
