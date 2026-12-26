<p align="right"><a href="README.md"><img src="../../../../../../../docs/assets/lang-zh.svg" alt="中文 · Switch to English" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../../../../../../README.zh.md) › [💻 源代码](../../../../../../README.zh.md) › [☕ Java 代码](../README.zh.md) › 📦 model</sub>

# 📦 数据

一些字段固定的表格，由其他部分填好再传下去，本身没有值得细看的逻辑。

| 文件 | 装着什么 |
| --- | --- |
| `OptimizationRequest` | 你发送的内容：提示词和规则设置 |
| `RuleConfig` | 一条规则的开关和设置 |
| `StepResult` | 一条规则做了什么：前后文字、省下的 token、改动列表 |
| `OptimizationResult` | 全部汇总：所有步骤、最终提示词、总数 |
| `QualityComparisonResult` | 两个回答和它们的分数 |
