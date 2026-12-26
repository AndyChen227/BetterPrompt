<p align="right"><a href="README.md"><img src="../../../../../../../../docs/assets/lang-zh.svg" alt="中文 · Switch to English" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../../../../../../../README.zh.md) › [💻 源代码](../../../../../../../README.zh.md) › [☕ Java 代码](../../README.zh.md) › [🧹 optimizer](../README.zh.md) › util</sub>

# 🧰 共用工具

| | 文件 | 做什么 |
| :-: | --- | --- |
| 🔒 | `ProtectedTextProcessor` | 找出引用和代码，只让规则改动它们外面的文字 |
| ✂️ | `SentenceSplitter` | 把文字切成句子，认识英文的 `.!?` 和中文的 `。！？；` |

它们是工具，不是规则，所以不会出现在网页上。

有一条保证由测试把关：把文字切成句子再拼回去，必须和原来一模一样。[为什么这很重要](../../../../../../../../docs/journal/README.zh.md)
