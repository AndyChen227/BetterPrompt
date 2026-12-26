<p align="right"><a href="README.zh.md"><img src="../../../../../../../../docs/assets/lang-en.svg" alt="English · 切换到中文" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../../../../../../../README.md) › [💻 Source code](../../../../../../../README.md) › [☕ Java code](../../README.md) › [🧹 optimizer](../README.md) › level1</sub>

# 1️⃣ Level 1: clean the text

One file per rule, listed in the order they run. Real examples: [the 16 rules](../../../../../../../../docs/rules.md).

| | File | Job |
| :-: | --- | --- |
| 👋 | `FillerRemovalRule` | Remove English greetings, polite openings and thanks |
| 🀄 | `ChineseFillerRemovalRule` | The same for Chinese |
| 🔠 | `CaseNormalizerRule` | Turn ALL CAPITALS into normal writing |
| 🏷️ | `TaskAnalyzerRule` | Note the kind of task, change nothing |
| 🗜️ | `SemanticCompressorRule` | Replace wordy phrases |
| 📐 | `StructureMinimizerRule` | Remove extra spaces and blank lines |
| 👯 | `DuplicateSentenceRemoverRule` | Remove repeated sentences |
| 🔁 | `DuplicatePhraseReducerRule` | Remove words said twice in a row |
| ❗ | `PunctuationNormalizerRule` | Shorten repeated punctuation |
| 🔢 | `NumberNormalizerRule` | Turn number words into digits |

🔒 Every rule here that changes text leaves quotes and code alone.
