<p align="right"><a href="README.md"><img src="../assets/lang-zh.svg" alt="中文 · Switch to English" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../README.zh.md) › [📘 文档](../README.zh.md) › 开发历程</sub>

# 📓 开发历程

从 2026 年 3 月的空文件夹，到 8 月的 16 条规则和 135 个测试。

```mermaid
timeline
    3 月 : 空项目 : 第一批规则 : 网页
    4 月 : Quality Check : AI Generate : 真实 token 计数
    5 月 : 删除重复内容 : 保护引用和代码
    6 月 : 整理 OpenAI 调用代码
    7 月 : 离线测试 : 第一条中文规则 : 新界面
    8 月 : 中文分句 : 中文引号
```

## 💡 四个教训

### 📉 先测量，再改进

到 7 月，我已经写了 15 条规则，感觉不错。然后我拿 16 个真实的中文提问来测，结果节省 **0%**。没有一条规则触发，因为所有词表都是英文的。早点测量，就能早点发现。从那以后，支持中文成了第一优先。

### 🐛 无害的小毛病也会变成错误

旧代码会丢掉单独出现的标点。英文里几乎遇不到这种情况。加入中文标点之后，`？！` 这样的组合很常见，于是开始丢字符。我起初怪旧代码，重新运行才发现它本来保留了这些字符，是我的改动弄丢的。现在有一个测试专门要求：把文字切成句子再拼回去，必须和原来一模一样。

### 0️⃣ 结果是零，也有价值

1.9.1 版修好了三个真实的错误。测试分数也涨了，于是我去查原因：用旧代码跑新的测试问题。数字完全相同，说明这些修复对分数的贡献是**零**，上涨全部来自新加的问题。这个检查我第一次也做错了，因为构建工具沿用了旧文件。

### 🔗 一处改动，三个地方

有条新规则在测试里毫无效果。规则本身没问题，是我只把它加进了程序和网页，漏了测试设置，而那里缺少的规则会被当成关闭。现在加新规则都按一份[三处清单](../../src/main/java/com/betterprompt/betterpromptbyandyy2/optimizer/README.zh.md#-添加一条规则)来核对。

## 🧭 做过的决定和理由

| 决定 | 理由 |
| --- | --- |
| 用固定规则，不用 AI | 免费、立刻完成，每处改动都说得清 |
| 每条规则一个类 | 添加、测试或删除一条规则，不会碰到别的规则 |
| 中文用单独的规则 | 词表和句子结构差别太大，没法共用 |
| 用真实的 token 计数，不数单词 | “省了多少 token”要和 AI 服务的计数一致 |
| 矛盾只提醒，不解决 | 只有写的人知道自己想要哪一个 |
| 真实样本和编写的样本分开报告 | 混在一起会让结果显得比实际更好 |

## 📚 最初的笔记

完整的开发日志、功能清单和最早的 README 约 310 KB，已经浓缩成现在这些页面。原文仍保存在项目历史里：[DEVLOG](https://github.com/AndyChen227/BetterPrompt/blob/59b2948/DEVLOG.md) · [FEATURES](https://github.com/AndyChen227/BetterPrompt/blob/59b2948/FEATURES.md) · [PRODUCT](https://github.com/AndyChen227/BetterPrompt/blob/59b2948/PRODUCT.md) · [README](https://github.com/AndyChen227/BetterPrompt/blob/59b2948/README.md)
