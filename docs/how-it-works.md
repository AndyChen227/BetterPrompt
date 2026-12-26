<p align="right"><a href="how-it-works.zh.md"><img src="assets/lang-en.svg" alt="English · 切换到中文" height="34"></a></p>

<sub>[🏠 BetterPrompt](../README.md) › [📘 Docs](README.md) › How it works</sub>

# ⚙️ How it works

You paste a prompt, press a button, and read the shorter version. Between those two moments the text passes through sixteen rules.

## 1️⃣ Paste a prompt and choose the rules

<img src="assets/screenshots/input.png" alt="First page: the prompt on the left, a list of rules with switches on the right" width="90%">

On the left is your prompt. If you have none at hand, the generator offers 45 ready-made samples. On the right, every rule has a switch, and three of them have a strength: **LOW**, **MID** or **HIGH**. Higher means it removes more, and takes more risk.

## 2️⃣ The rules run one after another

```mermaid
flowchart LR
    A["📝 Your prompt"] --> B["🔒 Lock quotes<br>and code"] --> C["🧹 Level 1<br>10 rules clean the text"] --> D["🎛️ Level 2<br>6 rules tidy the requests"] --> E["✅ Shorter prompt"]
```

Each rule receives the text the previous rule produced, makes its one kind of change, and writes down what it did. If a rule fails, its step is marked as an error, the text stays as it was, and the next rule carries on.

<img src="assets/screenshots/pipeline.png" alt="Second page: the first rule removed the greeting and the polite opening and saved 11 tokens" width="90%">

### 🔒 Some text is off limits

If your prompt contains a quotation or a piece of code, changing it would change your question. Those parts are locked before the rule looks at the text.

<img src="assets/protected-text.en.svg" alt="The words inside backquotes are locked, the words around them may be edited" width="100%">

Two rules do not respect the lock yet: *Sentence Budget* and *Length Control*, which simply cut off the end. That is one reason why both are switched off by default.

## 3️⃣ See what you saved

The [result page](../README.md) shows both versions side by side, with the tokens counted before and after and a bar for each rule. The count uses the same word list (`o200k_base`) as OpenAI's `gpt-4o-mini`, so it is a real count and not an estimate from the number of words.

## The two extras that use AI

Everything above runs on your own computer and is free. Two extras send text to OpenAI. They need your own key and cost a little money:

| | Extra | What it does |
| :-: | --- | --- |
| 🤖 | **AI Generate** | Writes a sample prompt for you to try |
| ⚖️ | **Quality Check** | Asks `gpt-4o-mini` both versions of your prompt, then has it score the two answers for relevance, density and clarity |

```bash
export OPENAI_API_KEY="your key"            # macOS, Linux
$env:OPENAI_API_KEY = "your key"            # Windows PowerShell
```

⚠️ Read the Quality Check score with care: the same AI writes the answers and grades them. It is a hint, not proof.

## The Benchmark page

The last page shows a saved test run from version 1.8.3 with 16 real questions. The newest numbers are in [`benchmark/`](../benchmark/README.md).

➡️ Next: [the 16 rules](rules.md)
