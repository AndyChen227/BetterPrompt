<p align="right"><a href="how-it-works.md"><img src="assets/lang-zh.svg" alt="中文 · Switch to English" height="34"></a></p>

<sub>[🏠 BetterPrompt](../README.zh.md) › [📘 文档](README.zh.md) › 工作原理</sub>

# ⚙️ 工作原理

贴上提示词，按一下按钮，就能看到变短后的版本。这中间，文字会依次经过十六条规则。

## 1️⃣ 贴上提示词，选择规则

<img src="assets/screenshots/input.png" alt="第一页：左边是提示词，右边是带开关的规则列表" width="90%">

左边是你的提示词。手头没有的话，生成器里有 45 段现成的样例。右边每条规则都有开关，其中三条还能选力度：**LOW**、**MID**、**HIGH**。力度越高删得越多，误删的风险也越大。

## 2️⃣ 规则一条接一条执行

```mermaid
flowchart LR
    A["📝 你的提示词"] --> B["🔒 锁住引用<br>和代码"] --> C["🧹 第一级<br>10 条规则清理文字"] --> D["🎛️ 第二级<br>6 条规则整理要求"] --> E["✅ 更短的提示词"]
```

每条规则拿到上一条的结果，只做自己那一种改动，并记下做了什么。如果某条规则出错，这一步会标成错误，文字保持原样，后面的规则继续执行。

<img src="assets/screenshots/pipeline.png" alt="第二页：第一条规则删掉了问候和礼貌开头，省了 11 个 token" width="90%">

### 🔒 有些文字不能碰

如果提示词里有引用或代码，改动它们就等于改了你的问题。所以规则处理文字之前，会先把这些部分锁住。

<img src="assets/protected-text.zh.svg" alt="反引号里的文字被锁住，外面的文字可以修改" width="100%">

目前有两条规则还不理会这把锁：*Sentence Budget* 和 *Length Control*，它们只是直接截掉结尾。这也是它们默认关闭的原因之一。

## 3️⃣ 看看省了多少

[结果页](../README.zh.md)把两个版本并排放在一起，列出前后的 token 数和每条规则省下的数量。计数用的词表（`o200k_base`）和 OpenAI 的 `gpt-4o-mini` 相同，所以是真实数字，不是按单词数估算的。

## 两个会用到 AI 的附加功能

上面这些都在你自己的电脑上运行，不花钱。另有两个附加功能会把文字发给 OpenAI，需要你自己的密钥，会产生少量费用：

| | 功能 | 做什么 |
| :-: | --- | --- |
| 🤖 | **AI Generate** | 替你写一段样例提示词 |
| ⚖️ | **Quality Check** | 把提示词的两个版本都拿去问 `gpt-4o-mini`，再让它从切题、信息密度、清晰度三方面给两个回答打分 |

```bash
export OPENAI_API_KEY="你的密钥"            # macOS、Linux
$env:OPENAI_API_KEY = "你的密钥"            # Windows PowerShell
```

⚠️ Quality Check 的分数要谨慎看待：写回答和打分的是同一个 AI，只能当参考，不能当证明。

## Benchmark 页

最后一页展示的是 1.8.3 版保存下来的一次测试，含 16 条真实提问。最新的数字在 [`benchmark/`](../benchmark/README.zh.md)。

➡️ 接着看：[十六条规则](rules.zh.md)
