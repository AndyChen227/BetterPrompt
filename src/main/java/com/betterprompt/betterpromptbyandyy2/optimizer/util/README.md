<p align="right"><a href="README.zh.md"><img src="../../../../../../../../docs/assets/lang-en.svg" alt="English · 切换到中文" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../../../../../../../README.md) › [💻 Source code](../../../../../../../README.md) › [☕ Java code](../../README.md) › [🧹 optimizer](../README.md) › util</sub>

# 🧰 Shared tools

| | File | What it does |
| :-: | --- | --- |
| 🔒 | `ProtectedTextProcessor` | Finds quotes and code, and lets a rule change only the text around them |
| ✂️ | `SentenceSplitter` | Cuts text into sentences, for English `.!?` and Chinese `。！？；` |

They are tools and not rules, so they do not appear on the web page.

One promise is checked by a test: if you cut a text into sentences and join them again, you get exactly the same text. [Why that matters](../../../../../../../../docs/journal/README.md)
