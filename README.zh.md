<p align="right"><a href="README.md"><img src="docs/assets/lang-zh.svg" alt="中文 · Switch to English" height="34"></a></p>

<div align="center">

# ✂️ BetterPrompt

**把发给 AI 的文字变短，而且不用再花钱请另一个 AI 来改。**<br>
我用 Java 写的一个网页应用：十六条小规则逐条清理提示词，每一处改动都摆给你看。

![Java 21](https://img.shields.io/badge/Java-21-E76F00) ![Spring Boot 3.5](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F) ![135 个测试](https://img.shields.io/badge/tests-135-27AE60) [![MIT](https://img.shields.io/badge/license-MIT-2F80ED)](LICENSE)

<img src="docs/assets/screenshots/token-analysis.png" alt="结果页：原提示词 60 个 token，优化后 27 个，节省 55%" width="86%">

[📘 文档](docs/README.zh.md) &nbsp;·&nbsp; [🧹 十六条规则](docs/rules.zh.md) &nbsp;·&nbsp; [📊 测试结果](benchmark/README.zh.md) &nbsp;·&nbsp; [🚦 进度](docs/status.zh.md) &nbsp;·&nbsp; [💻 代码](src/README.zh.md)

</div>

## 👀 它能做什么

ChatGPT 这类 AI 服务按 **token** 收费，一个 token 大约是一个短单词或一两个汉字。寒暄、重复的句子、啰嗦的说法都要花 token，却没有带来任何信息。BetterPrompt 在你自己的电脑上把它们删掉。

<img src="docs/assets/overview.zh.svg" alt="60 个 token 的提示词经过两级共 16 条规则，变成 27 个 token" width="100%">

<sub>这是默认设置下的真实运行结果，提示词是我特意写的，好让更多规则触发。普通提示词能缩短的幅度小得多，见[测试结果](benchmark/README.zh.md)。</sub>

## 🚦 做到哪一步了

<img src="docs/assets/progress.zh.svg" alt="七个里程碑：五个已完成，中文提示词正在做，长对话还没开始" width="100%">

| | 部分 | 现状 |
| :-: | --- | --- |
| ✅ | 🧹 清理规则 | 共 16 条，默认打开 14 条 |
| ✅ | 🖥️ 网页 | 展示每条规则执行前后的文字 |
| ✅ | 🛡️ 内容保护 | 提示词里的引用和代码不会被改动 |
| ✅ | 🧪 自动测试 | 135 个测试全部通过 |
| 🔨 | 🀄 中文提示词 | 能用，但在 20 条中文提问上平均只省 4.3% |
| ⏳ | 💬 长对话 | 还没做 |

## 🔍 三个值得看的地方

- 🧾 **改了什么，一目了然。** 每条规则都会报告删了什么、省了多少 token，改错了很容易发现。→ [工作原理](docs/how-it-works.zh.md)
- 📉 **一次推翻我想法的测试。** 第一次用真实中文提问测量，结果是节省 0%。这个结果改变了项目的方向。→ [测试结果](benchmark/README.zh.md)
- 🐛 **悄悄消失的标点。** 让规则认识中文标点之后，有些标点反而不见了。这里写了我是怎么发现的。→ [开发历程](docs/journal/README.zh.md)

## 🗂️ 仓库里有什么

| <a href="docs/README.zh.md"><img src="docs/assets/folder-docs.svg" alt="docs" width="150"></a> | <a href="src/README.zh.md"><img src="docs/assets/folder-src.svg" alt="src" width="150"></a> | <a href="benchmark/README.zh.md"><img src="docs/assets/folder-benchmark.svg" alt="benchmark" width="150"></a> |
| :-: | :-: | :-: |
| **[`docs/`](docs/README.zh.md)** | **[`src/`](src/README.zh.md)** | **[`benchmark/`](benchmark/README.zh.md)** |
| 工作原理、每条规则的例子、进度、开发历程 | Java 程序、网页和测试，每个文件夹都有说明 | 测试用的提示词，以及程序在上面的表现 |

<sub>首页上其余的文件（`pom.xml`、`mvnw`、`mvnw.cmd`、`.mvn`）属于构建工具 Maven，必须放在这里。</sub>

## ▶️ 试一试

只需要 Java 21，不用再装别的。

```bash
git clone https://github.com/AndyChen227/BetterPrompt.git
cd BetterPrompt
./mvnw spring-boot:run        # Windows 上用：mvnw.cmd spring-boot:run
```

然后打开 <http://localhost:8080>。缩短提示词不需要任何账号。只有 *AI Generate* 和 *Quality Check* 两个附加功能会调用 OpenAI，需要[你自己的密钥](docs/how-it-works.zh.md#两个会用到-ai-的附加功能)。

---

<sub>作者 Andy。[MIT 许可证](LICENSE)。</sub>
