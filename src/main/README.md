<p align="right"><a href="README.zh.md"><img src="../../docs/assets/lang-en.svg" alt="English · 切换到中文" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../README.md) › [💻 Source code](../README.md) › main</sub>

# 🏗️ The program

| Folder | What is inside |
| --- | --- |
| ☕ [`java/…`](java/com/betterprompt/betterpromptbyandyy2/README.md) | The part that does the work |
| 🖥️ `resources/static/` | The web page you see |
| ⚙️ `resources/application.properties` | Settings: the port (8080) and the OpenAI connection |

## 🖥️ The web page

Written in plain HTML, CSS and JavaScript, without a framework.

| File | Role |
| --- | --- |
| `index.html` | What is on the five pages |
| `style.css` | How it looks |
| `app.js` | What the buttons do, and which rules are on at the start |
| `benchmark-results.json` | The saved test run shown on the Benchmark page |

🔑 The settings file contains no key. The program reads it from the environment variable `OPENAI_API_KEY`.

<sub>These files are explained here and not in their own folder, because everything inside `resources/` is packed into the program.</sub>
