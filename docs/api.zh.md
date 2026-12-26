<p align="right"><a href="api.md"><img src="assets/lang-zh.svg" alt="中文 · Switch to English" height="34"></a></p>

<sub>[🏠 BetterPrompt](../README.zh.md) › [📘 文档](README.zh.md) › 接口</sub>

# 🔌 从别的程序里调用

这一页写给开发者。网页用的也是这四个地址。

| | 地址 | 用途 | 需要 OpenAI 密钥 |
| :-: | --- | --- | :-: |
| ✂️ | `POST /api/optimize` | 缩短一条提示词 | 否 |
| 📋 | `GET /api/rules` | 列出所有规则的 id、名称、级别和说明 | 否 |
| 🎲 | `GET /api/generator/prompt` | 取一段样例提示词 | 仅 `source=ai` 时 |
| ⚖️ | `POST /api/compare` | 比较两条提示词得到的回答 | 是 |

## ✂️ 缩短一条提示词

```bash
curl -X POST http://localhost:8080/api/optimize \
  -H "Content-Type: application/json" \
  -d '{
    "prompt": "Hello! Could you please explain recursion? Thanks in advance!",
    "rules": { "fillerRemoval": { "enabled": true, "params": { "aggressiveness": 50 } } }
  }'
```

返回结果如下，这里做了删减（实际上 16 条规则各有一个步骤）：

```json
{
  "steps": [
    {
      "ruleName": "Filler Removal",
      "ruleLevel": "Level 1",
      "inputText": "Hello! Could you please explain recursion? Thanks in advance!",
      "outputText": "Explain recursion?",
      "tokensBefore": 12,
      "tokensAfter": 3,
      "tokensSaved": 9,
      "changes": ["[aggressiveness=MEDIUM] 删除强寒暄: 'Hello!'", "…"],
      "status": "done"
    }
  ],
  "finalPrompt": "Explain recursion?",
  "tokenStats": { "original": 12, "final": 3, "compressionRate": 75.0, "byRule": { "Filler Removal": 9 } }
}
```

- ⚠️ `rules` 里**没写**的规则会当成关闭。
- `status` 是 `done`、`skipped` 或 `error`。
- 提示词为空时返回状态码 400。

### 可调的设置

| 规则 id | 设置 | 默认值 |
| --- | --- | --- |
| `fillerRemoval`, `chineseFillerRemoval` | `aggressiveness` | 50 |
| `semanticCompressor` | `compressionLevel` | 50 |
| `caseNormalizer` | `uppercaseRatioThreshold`, `minLetters` | 0.9, 8 |
| `duplicateSentenceRemover` | `caseInsensitive`, `keepFirst` | true, true |
| `duplicatePhraseReducer` | `maxPhraseLength`, `caseInsensitive` | 3, true |
| `sentenceBudget` | `maxSentences` | 3 |
| `lengthControl` | `maxWords` | 50 |

力度取 0 到 100：30 以内是 LOW，70 以内是 MID，再往上是 HIGH。其余规则没有设置，它们的 id 可以用 `GET /api/rules` 查到。

## 🎲 取一段样例提示词

`GET /api/generator/prompt?type=DEBUG&verbosity=LOW&source=template`

| 参数 | 可选值 | 默认值 |
| --- | --- | --- |
| `type` | `CODING` `EXPLAIN` `DEBUG` `WRITING` `COMPARE` | |
| `verbosity` | `LOW` `MEDIUM` `HIGH` | |
| `source` | `template`（内置）或 `ai`（OpenAI） | `template` |

## ⚖️ 比较两条提示词

发送 `originalPrompt`、`optimizedPrompt`、`tokensBefore` 和 `tokensAfter`。你会得到两个回答、各自三项 1 到 10 的分数、一段中文总结，以及 `optimizationScore`：平均每个 token 带来的质量变化了百分之多少。

| `optimizationScore` | `verdict` |
| --- | --- |
| 20 及以上 | 显著提升 |
| 5 到 20 | 轻微提升 |
| −5 到 5 | 无明显变化 |
| 低于 −5 | 优化后变差 |
