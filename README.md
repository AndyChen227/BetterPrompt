<p align="right"><a href="README.zh.md"><img src="docs/assets/lang-en.svg" alt="English · 切换到中文" height="34"></a></p>

<div align="center">

# ✂️ BetterPrompt

**Makes the text you send to an AI shorter, without paying another AI to do it.**<br>
A web app I wrote in Java. Sixteen small rules clean up a prompt and show every change they made.

![Java 21](https://img.shields.io/badge/Java-21-E76F00) ![Spring Boot 3.5](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F) ![135 tests](https://img.shields.io/badge/tests-135-27AE60) [![MIT](https://img.shields.io/badge/license-MIT-2F80ED)](LICENSE)

<img src="docs/assets/screenshots/token-analysis.png" alt="The result page: the original prompt had 60 tokens, the optimized one has 27, a saving of 55 percent" width="86%">

[📘 Docs](docs/README.md) &nbsp;·&nbsp; [🧹 The 16 rules](docs/rules.md) &nbsp;·&nbsp; [📊 Test results](benchmark/README.md) &nbsp;·&nbsp; [🚦 Status](docs/status.md) &nbsp;·&nbsp; [💻 Code](src/README.md)

</div>

## 👀 What it does

AI services such as ChatGPT charge by the **token**, a piece of text about the size of a short word. Greetings, repeated sentences and wordy phrases all cost tokens and add nothing. BetterPrompt removes them on your own computer.

<img src="docs/assets/overview.en.svg" alt="A 60-token prompt passes through 16 rules in two levels and comes out with 27 tokens" width="100%">

<sub>This is a real run with the default settings, using a prompt I wrote to trigger many rules. Ordinary prompts shrink much less: see the [test results](benchmark/README.md).</sub>

## 🚦 Where it stands

<img src="docs/assets/progress.en.svg" alt="Road with seven milestones: five done, Chinese prompts in progress, longer chats not started" width="100%">

| | Part | Today |
| :-: | --- | --- |
| ✅ | 🧹 Cleaning rules | 16 rules, 14 switched on by default |
| ✅ | 🖥️ Web page | Shows the text before and after each rule |
| ✅ | 🛡️ Protection | Quotes and code inside a prompt are never changed |
| ✅ | 🧪 Automatic tests | 135 tests pass |
| 🔨 | 🀄 Chinese prompts | Works, but saves only 4.3% on average on 20 Chinese questions |
| ⏳ | 💬 Long conversations | Not built yet |

## 🔍 Three things worth a look

- 🧾 **Nothing is hidden.** Each rule reports what it removed and how many tokens that saved, so a bad edit is easy to spot. → [How it works](docs/how-it-works.md)
- 📉 **A test that proved me wrong.** The first measurement on real Chinese questions showed 0% saved. That result changed the direction of the project. → [Test results](benchmark/README.md)
- 🐛 **Punctuation that quietly vanished.** Teaching the rules about Chinese punctuation made some of it disappear. Here is how I found it. → [Development story](docs/journal/README.md)

## 🗂️ What is in this repository

| <a href="docs/README.md"><img src="docs/assets/folder-docs.svg" alt="docs" width="150"></a> | <a href="src/README.md"><img src="docs/assets/folder-src.svg" alt="src" width="150"></a> | <a href="benchmark/README.md"><img src="docs/assets/folder-benchmark.svg" alt="benchmark" width="150"></a> |
| :-: | :-: | :-: |
| **[`docs/`](docs/README.md)** | **[`src/`](src/README.md)** | **[`benchmark/`](benchmark/README.md)** |
| How it works, every rule with an example, status, development story | The Java program, the web page and the tests, each folder explained | The sample prompts and what the program achieves on them |

<sub>The other files on this page (`pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn`) belong to Maven, the tool that builds the program. They have to stay here.</sub>

## ▶️ Try it

You need Java 21. Nothing else has to be installed.

```bash
git clone https://github.com/AndyChen227/BetterPrompt.git
cd BetterPrompt
./mvnw spring-boot:run        # on Windows: mvnw.cmd spring-boot:run
```

Then open <http://localhost:8080>. Shortening prompts works without any account. Only two extras, *AI Generate* and *Quality Check*, call OpenAI and need [your own key](docs/how-it-works.md#the-two-extras-that-use-ai).

---

<sub>Built by Andy. [MIT License](LICENSE).</sub>
