<p align="right"><a href="README.zh.md"><img src="../../../../../../../docs/assets/lang-en.svg" alt="English · 切换到中文" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../../../../../../README.md) › [💻 Source code](../../../../../../README.md) › [☕ Java code](../README.md) › 📦 model</sub>

# 📦 The data

Forms with fixed fields that the other parts fill in and pass on. They contain no logic worth reading.

| File | Holds |
| --- | --- |
| `OptimizationRequest` | What you send: the prompt and the rule settings |
| `RuleConfig` | One rule's switch and settings |
| `StepResult` | What one rule did: text before and after, tokens saved, list of changes |
| `OptimizationResult` | Everything together: all steps, the final prompt, the totals |
| `QualityComparisonResult` | The two answers and their scores |
