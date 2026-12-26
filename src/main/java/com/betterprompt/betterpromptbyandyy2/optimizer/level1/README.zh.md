<p align="right"><a href="README.md"><img src="../../../../../../../../docs/assets/lang-zh.svg" alt="中文 · Switch to English" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../../../../../../../README.zh.md) › [💻 源代码](../../../../../../../README.zh.md) › [☕ Java 代码](../../README.zh.md) › [🧹 optimizer](../README.zh.md) › level1</sub>

# 1️⃣ 第一级：清理文字

每条规则一个文件，按执行顺序排列。真实例子见[十六条规则](../../../../../../../../docs/rules.zh.md)。

| | 文件 | 做什么 |
| :-: | --- | --- |
| 👋 | `FillerRemovalRule` | 删除英文寒暄、礼貌开头和道谢 |
| 🀄 | `ChineseFillerRemovalRule` | 同上，针对中文 |
| 🔠 | `CaseNormalizerRule` | 把全大写改成正常写法 |
| 🏷️ | `TaskAnalyzerRule` | 记下任务类型，不改文字 |
| 🗜️ | `SemanticCompressorRule` | 替换啰嗦的短语 |
| 📐 | `StructureMinimizerRule` | 删除多余的空格和空行 |
| 👯 | `DuplicateSentenceRemoverRule` | 删除重复的句子 |
| 🔁 | `DuplicatePhraseReducerRule` | 删除连着说两遍的词 |
| ❗ | `PunctuationNormalizerRule` | 缩短重复的标点 |
| 🔢 | `NumberNormalizerRule` | 把数字单词变成数字 |

🔒 这里会改动文字的规则，都不碰引用和代码。
