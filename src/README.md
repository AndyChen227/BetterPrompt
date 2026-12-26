<p align="right"><a href="README.zh.md"><img src="../docs/assets/lang-en.svg" alt="English · 切换到中文" height="34"></a></p>

<sub>[🏠 BetterPrompt](../README.md) › 💻 Source code</sub>

# 💻 Source code

```mermaid
flowchart LR
    W["🖥️ Web page"] -->|sends the prompt| A["🚪 api<br>receives it"] --> E["🧹 optimizer<br>runs the 16 rules"] --> A -->|shorter prompt| W
    A -.->|only for the AI extras| S["☁️ service<br>talks to OpenAI"]
```

| Folder | What is inside |
| --- | --- |
| [`main/`](main/README.md) | The program: the Java code and the web page |
| [`test/`](test/README.md) | 135 automatic tests and the offline benchmark |

👉 The heart of the project is [`optimizer/`](../src/main/java/com/betterprompt/betterpromptbyandyy2/optimizer/README.md).

<sub>The long path `java/com/betterprompt/betterpromptbyandyy2/` is a Java convention. The name comes from an early version.</sub>
