<p align="right"><a href="rules.zh.md"><img src="assets/lang-en.svg" alt="English · 切换到中文" height="34"></a></p>

<sub>[🏠 BetterPrompt](../README.md) › [📘 Docs](README.md) › The 16 rules</sub>

# 🧹 The 16 rules

They always run in this order. Every example below is a real run of that one rule.

## Level 1: clean the text

| | Rule | What it removes | Before | After | Tokens |
| :-: | --- | --- | --- | --- | :-: |
| 👋 | **Filler Removal** | Greetings, polite openings, closing thanks | `Hello! Could you please explain recursion? Thanks in advance!` | `Explain recursion?` | 12 → 3 |
| 🀄 | **Chinese Filler Removal** | The same for Chinese; skipped when there is no Chinese | `我想问一下，请解释递归。谢谢` | `解释递归。` | 10 → 4 |
| 🔠 | **Case Normalizer** | Text written entirely in capitals | `EXPLAIN HOW RECURSION WORKS.` | `Explain how recursion works.` | 11 → 5 |
| 🏷️ | **Task Analyzer** | Nothing: it only notes the kind of task (here: debugging) | `Fix the bug in this loop.` | `Fix the bug in this loop.` | 7 → 7 |
| 🗜️ | **Semantic Compressor** | Wordy phrases, from a fixed list of up to 29 | `Read it in order to make a decision.` | `Read it to decide.` | 9 → 5 |
| 📐 | **Structure Minimizer** | Extra spaces and blank lines (⏎ marks a line break) | `Explain   recursion.  ⏎⏎⏎⏎Then   stop.` | `Explain recursion.⏎⏎Then stop.` | 10 → 6 |
| 👯 | **Duplicate Sentence Remover** | A sentence that appears twice | `Explain recursion. Explain recursion.` | `Explain recursion.` | 6 → 3 |
| 🔁 | **Duplicate Phrase Reducer** | A word or short phrase said twice in a row | `Explain it step by step step by step.` | `Explain it step by step.` | 9 → 6 |
| ❗ | **Punctuation Normalizer** | Repeated punctuation | `Is this right?? Sure!! Hmm....` | `Is this right? Sure! Hmm...` | 8 → 8 |
| 🔢 | **Number Normalizer** | Numbers written as words | `Give two hundred and fifty three words, fifty percent examples.` | `Give 253 words, 50% examples.` | 12 → 10 |

## Level 2: tidy the requests about the answer

| | Rule | What it removes | Before | After | Tokens |
| :-: | --- | --- | --- | --- | :-: |
| 📋 | **Output Format Deduplicator** | A second request for the same format | `Explain recursion. Please use bullet points. Answer as a list.` | `Explain recursion. Please use bullet points.` | 13 → 8 |
| 📏 | **Constraint Deduplicator** | A second request of the same kind, such as "be short" | `Explain recursion. Be concise. Keep it short.` | `Explain recursion. Be concise.` | 10 → 6 |
| ⚠️ | **Instruction Conflict Detector** | Nothing: it only warns about requests that contradict each other | `Be concise. Give a detailed explanation.` | `Be concise. Give a detailed explanation.` | 8 → 8 |
| ✂️ | **Sentence Budget (off)** | Everything after the first 3 sentences | `One. Two. Three. Four.` | `One. Two. Three. ...` | 8 → 7 |
| ✂️ | **Length Control (off)** | Everything after a word limit (default 50, here 5) | `Explain recursion with a very simple example please.` | `Explain recursion with a very...` | 9 → 6 |
| 🔣 | **Format Control** | Long names of formats, replaced by a symbol | `Answer with bullet points: a, b.` | `Answer with • a, b.` | 9 → 7 |

## 🎚️ How strong should it be?

*Filler Removal*, *Chinese Filler Removal* and *Semantic Compressor* have three strengths. The default is **MID**.

| | Strength | Example: Chinese Filler Removal |
| :-: | --- | --- |
| 🟢 | **LOW** | Removes separate polite sentences and thanks |
| 🟡 | **MID** | Also removes a polite word at the start of a sentence, such as 请 ("please") |
| 🔴 | **HIGH** | Also unwraps polite questions: `你可以解释递归吗？谢谢` becomes `解释递归` |

## 🤏 When unsure, keep it

- A rule only acts on patterns it knows for certain. There is no guessing by an AI.
- Phrases that carry meaning are on a keep list, for example 不要给我答案 ("do not give me the answer").
- Conflicts are reported and never resolved for you, because only you know which request you meant.

## 🚧 What the rules cannot do yet

- 🀄 The Level 2 rules and *Semantic Compressor* know only English phrases. Chinese sentences are split correctly but nothing in them matches.
- ✂️ *Sentence Budget* and *Length Control* cut off the end without judging what is important. That is why they start switched off.

💻 The code: [`level1/`](../src/main/java/com/betterprompt/betterpromptbyandyy2/optimizer/level1/README.md) and [`level2/`](../src/main/java/com/betterprompt/betterpromptbyandyy2/optimizer/level2/README.md)
