<p align="right"><a href="README.zh.md"><img src="../../../../../../../docs/assets/lang-en.svg" alt="English · 切换到中文" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../../../../../../README.md) › [💻 Source code](../../../../../../README.md) › [☕ Java code](../README.md) › ☁️ service</sub>

# ☁️ The connection to OpenAI

`OpenAiChatClient.java` is the only file that talks to the internet. It sends a question to OpenAI and returns the answer. The two AI extras use it; the 16 rules never do.

🔑 It reads the key from `OPENAI_API_KEY`. Without a key it says so and sends nothing.
