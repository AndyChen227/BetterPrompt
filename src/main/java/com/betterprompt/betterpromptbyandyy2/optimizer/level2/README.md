<p align="right"><a href="README.zh.md"><img src="../../../../../../../../docs/assets/lang-en.svg" alt="English · 切换到中文" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../../../../../../../README.md) › [💻 Source code](../../../../../../../README.md) › [☕ Java code](../../README.md) › [🧹 optimizer](../README.md) › level2</sub>

# 2️⃣ Level 2: tidy the requests about the answer

These rules look at sentences such as "use bullet points" or "be concise". They run after Level 1, in this order. Real examples: [the 16 rules](../../../../../../../../docs/rules.md).

| | File | Job | At the start |
| :-: | --- | --- | :-: |
| 📋 | `OutputFormatDeduplicatorRule` | Keep only the first request for a format | on |
| 📏 | `ConstraintDeduplicatorRule` | Keep only the first request of a kind | on |
| ⚠️ | `InstructionConflictDetectorRule` | Warn about contradictions, change nothing | on |
| ✂️ | `SentenceBudgetRule` | Keep the first few sentences | off |
| ✂️ | `LengthControlRule` | Keep the first few words | off |
| 🔣 | `FormatControlRule` | Replace format names with symbols | on |

🚧 The phrases these rules look for are English only.
