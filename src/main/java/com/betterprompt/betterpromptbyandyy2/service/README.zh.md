<p align="right"><a href="README.md"><img src="../../../../../../../docs/assets/lang-zh.svg" alt="中文 · Switch to English" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../../../../../../README.zh.md) › [💻 源代码](../../../../../../README.zh.md) › [☕ Java 代码](../README.zh.md) › ☁️ service</sub>

# ☁️ 和 OpenAI 的连接

`OpenAiChatClient.java` 是唯一会联网的文件：把问题发给 OpenAI，再把回答带回来。只有两个 AI 附加功能会用到它，16 条规则从不联网。

🔑 它从 `OPENAI_API_KEY` 读取密钥。没有密钥时会直接说明，不发送任何内容。
