<p align="right"><a href="README.md"><img src="../../docs/assets/lang-zh.svg" alt="中文 · Switch to English" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../README.zh.md) › [💻 源代码](../README.zh.md) › test</sub>

# 🧪 测试

测试用已知的输入运行程序，再和应有的结果比较。不需要联网，也不需要密钥。

```bash
./mvnw test
```

| 文件夹（在 `java/…` 里） | 检查什么 |
| --- | --- |
| `optimizer/level1/`、`optimizer/level2/` | 各条规则，大多有自己的测试文件，也包括必须保持不变的文字 |
| `optimizer/util/` | 切分句子，保护引用和代码（46 个测试） |
| `optimizer/RuleEngineTest` | 一条规则出错，不影响其他规则 |
| `api/`、`generator/`、`service/` | 有问题的请求，以及和 OpenAI 的连接，用替身代替真实服务 |
| `benchmark/` | [离线评测](../../benchmark/README.zh.md)，只有明确要求时才运行 |

➕ `benchmark/DefaultRuleConfigs` 照抄了网页的初始设置，两边要一起改。
