<p align="right"><a href="README.md"><img src="../../../../../../../docs/assets/lang-zh.svg" alt="中文 · Switch to English" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../../../../../../README.zh.md) › [💻 源代码](../../../../../../README.zh.md) › [☕ Java 代码](../README.zh.md) › 🧹 optimizer</sub>

# 🧹 规则和引擎

可以想象成一条工厂流水线：引擎负责传送文字，每条规则是一个只做一件事的工人。

| 文件或文件夹 | 作用 |
| --- | --- |
| `Rule.java` | 约定：每条规则必须会做什么 |
| `RuleEngine.java` | 按顺序执行规则，记录每一步，有规则出错也继续 |
| `TokenCounter.java` | 按 `gpt-4o-mini` 的方式计算 token |
| [`level1/`](level1/README.zh.md) | 10 条清理文字的规则 |
| [`level2/`](level2/README.zh.md) | 6 条处理回答要求的规则 |
| [`util/`](util/README.zh.md) | 很多规则共用的两个工具 |

## ➕ 添加一条规则

1. 在 `level1/` 或 `level2/` 里写一个遵守 `Rule` 约定的类。
2. 在**三个地方**登记，漏掉就会被当成关闭：
   - [`config/RuleRegistryConfig.java`](../config/README.zh.md) 里的名单
   - `app.js` 里的初始设置，以及 `index.html` 里的一张卡片
   - `DefaultRuleConfigs.java` 里的测试设置
3. 写测试，其中要有一段它不该改动的文字。
