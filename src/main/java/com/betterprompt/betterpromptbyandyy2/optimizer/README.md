<p align="right"><a href="README.zh.md"><img src="../../../../../../../docs/assets/lang-en.svg" alt="English · 切换到中文" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../../../../../../README.md) › [💻 Source code](../../../../../../README.md) › [☕ Java code](../README.md) › 🧹 optimizer</sub>

# 🧹 The rules and their engine

Think of a factory line. The engine moves the text along, and each rule is a worker who does one job.

| File or folder | Role |
| --- | --- |
| `Rule.java` | The contract: what every rule must be able to do |
| `RuleEngine.java` | Runs the rules in order, records each step, carries on if one fails |
| `TokenCounter.java` | Counts tokens the way `gpt-4o-mini` does |
| [`level1/`](level1/README.md) | 10 rules that clean the text |
| [`level2/`](level2/README.md) | 6 rules for requests about the answer |
| [`util/`](util/README.md) | Two tools that many rules share |

## ➕ Adding a rule

1. Write a class that follows `Rule`, in `level1/` or `level2/`.
2. Add it in **three places**, otherwise it counts as switched off:
   - the list in [`config/RuleRegistryConfig.java`](../config/README.md)
   - the start settings in `app.js`, plus a card in `index.html`
   - the test settings in `DefaultRuleConfigs.java`
3. Write a test, including a text it must leave alone.
