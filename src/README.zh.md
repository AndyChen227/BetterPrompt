<p align="right"><a href="README.md"><img src="../docs/assets/lang-zh.svg" alt="中文 · Switch to English" height="34"></a></p>

<sub>[🏠 BetterPrompt](../README.zh.md) › 💻 源代码</sub>

# 💻 源代码

```mermaid
flowchart LR
    W["🖥️ 网页"] -->|发送提示词| A["🚪 api<br>接收"] --> E["🧹 optimizer<br>执行 16 条规则"] --> A -->|更短的提示词| W
    A -.->|仅 AI 附加功能| S["☁️ service<br>和 OpenAI 通信"]
```

| 文件夹 | 里面是什么 |
| --- | --- |
| [`main/`](main/README.zh.md) | 程序本身：Java 代码和网页 |
| [`test/`](test/README.zh.md) | 135 个自动测试和离线评测 |

👉 项目的核心在 [`optimizer/`](../src/main/java/com/betterprompt/betterpromptbyandyy2/optimizer/README.zh.md)。

<sub>`java/com/betterprompt/betterpromptbyandyy2/` 这么长的路径是 Java 的惯例，名字来自早期版本。</sub>
