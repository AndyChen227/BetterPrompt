<p align="right"><a href="rules.md"><img src="assets/lang-zh.svg" alt="中文 · Switch to English" height="34"></a></p>

<sub>[🏠 BetterPrompt](../README.zh.md) › [📘 文档](README.zh.md) › 十六条规则</sub>

# 🧹 十六条规则

它们总是按这个顺序执行。下面每个例子都是单独运行那条规则得到的真实结果。

## 第一级：清理文字

| | 规则 | 处理什么 | 处理前 | 处理后 | token |
| :-: | --- | --- | --- | --- | :-: |
| 👋 | **Filler Removal** | 寒暄、礼貌开头、结尾道谢 | `Hello! Could you please explain recursion? Thanks in advance!` | `Explain recursion?` | 12 → 3 |
| 🀄 | **Chinese Filler Removal** | 同上，针对中文；没有中文时自动跳过 | `我想问一下，请解释递归。谢谢` | `解释递归。` | 10 → 4 |
| 🔠 | **Case Normalizer** | 全大写的文字 | `EXPLAIN HOW RECURSION WORKS.` | `Explain how recursion works.` | 11 → 5 |
| 🏷️ | **Task Analyzer** | 不删任何东西，只记下任务类型（这里是排查错误） | `Fix the bug in this loop.` | `Fix the bug in this loop.` | 7 → 7 |
| 🗜️ | **Semantic Compressor** | 啰嗦的短语，按固定词表替换，最多 29 组 | `Read it in order to make a decision.` | `Read it to decide.` | 9 → 5 |
| 📐 | **Structure Minimizer** | 多余的空格和空行（⏎ 表示换行） | `Explain   recursion.  ⏎⏎⏎⏎Then   stop.` | `Explain recursion.⏎⏎Then stop.` | 10 → 6 |
| 👯 | **Duplicate Sentence Remover** | 出现两次的句子 | `Explain recursion. Explain recursion.` | `Explain recursion.` | 6 → 3 |
| 🔁 | **Duplicate Phrase Reducer** | 连着说两遍的词或短语 | `Explain it step by step step by step.` | `Explain it step by step.` | 9 → 6 |
| ❗ | **Punctuation Normalizer** | 重复的标点 | `Is this right?? Sure!! Hmm....` | `Is this right? Sure! Hmm...` | 8 → 8 |
| 🔢 | **Number Normalizer** | 用单词写的数字 | `Give two hundred and fifty three words, fifty percent examples.` | `Give 253 words, 50% examples.` | 12 → 10 |

## 第二级：整理对回答的要求

| | 规则 | 处理什么 | 处理前 | 处理后 | token |
| :-: | --- | --- | --- | --- | :-: |
| 📋 | **Output Format Deduplicator** | 对同一种格式的重复要求 | `Explain recursion. Please use bullet points. Answer as a list.` | `Explain recursion. Please use bullet points.` | 13 → 8 |
| 📏 | **Constraint Deduplicator** | 同类要求的重复，比如“简短一点”说了两次 | `Explain recursion. Be concise. Keep it short.` | `Explain recursion. Be concise.` | 10 → 6 |
| ⚠️ | **Instruction Conflict Detector** | 不删任何东西，只提醒互相矛盾的要求 | `Be concise. Give a detailed explanation.` | `Be concise. Give a detailed explanation.` | 8 → 8 |
| ✂️ | **Sentence Budget（默认关闭）** | 第 3 句之后的内容 | `One. Two. Three. Four.` | `One. Two. Three. ...` | 8 → 7 |
| ✂️ | **Length Control（默认关闭）** | 超出词数上限的内容（默认 50，这里设为 5） | `Explain recursion with a very simple example please.` | `Explain recursion with a very...` | 9 → 6 |
| 🔣 | **Format Control** | 把格式的长名称换成符号 | `Answer with bullet points: a, b.` | `Answer with • a, b.` | 9 → 7 |

## 🎚️ 力度选多大？

*Filler Removal*、*Chinese Filler Removal* 和 *Semantic Compressor* 有三档力度，默认是 **MID**。

| | 力度 | 以 Chinese Filler Removal 为例 |
| :-: | --- | --- |
| 🟢 | **LOW** | 删掉独立的客套句和道谢 |
| 🟡 | **MID** | 再删掉句首的礼貌用词，比如“请” |
| 🔴 | **HIGH** | 再拆掉礼貌的问法：`你可以解释递归吗？谢谢` 变成 `解释递归` |

## 🤏 拿不准就不删

- 规则只处理它确定认识的写法，不靠 AI 去猜。
- 有实际含义的说法在保留名单里，比如“不要给我答案”。
- 互相矛盾的要求只提醒，不替你决定，因为只有你知道自己想要哪一个。

## 🚧 现在还做不到的

- 🀄 第二级规则和 *Semantic Compressor* 只认识英文短语。中文句子能正确切分，但匹配不到任何内容。
- ✂️ *Sentence Budget* 和 *Length Control* 会直接截掉结尾，不判断哪些内容重要，所以默认关闭。

💻 代码在 [`level1/`](../src/main/java/com/betterprompt/betterpromptbyandyy2/optimizer/level1/README.zh.md) 和 [`level2/`](../src/main/java/com/betterprompt/betterpromptbyandyy2/optimizer/level2/README.zh.md)
