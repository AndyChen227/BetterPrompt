<p align="right"><a href="README.md"><img src="../../docs/assets/lang-zh.svg" alt="中文 · Switch to English" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../README.zh.md) › [💻 源代码](../README.zh.md) › main</sub>

# 🏗️ 程序本身

| 文件夹 | 里面是什么 |
| --- | --- |
| ☕ [`java/…`](java/com/betterprompt/betterpromptbyandyy2/README.zh.md) | 真正干活的部分 |
| 🖥️ `resources/static/` | 你看到的网页 |
| ⚙️ `resources/application.properties` | 设置：端口（8080）和 OpenAI 连接 |

## 🖥️ 网页

直接用 HTML、CSS 和 JavaScript 写成，没有用框架。

| 文件 | 作用 |
| --- | --- |
| `index.html` | 五个页面上有什么 |
| `style.css` | 长什么样 |
| `app.js` | 按钮做什么，以及一开始打开哪些规则 |
| `benchmark-results.json` | Benchmark 页展示的那次测试结果 |

🔑 设置文件里没有密钥，程序从环境变量 `OPENAI_API_KEY` 读取。

<sub>这些文件在这里说明，没有放进它们自己的文件夹，因为 `resources/` 里的所有东西都会被打包进程序。</sub>
