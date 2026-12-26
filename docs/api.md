<p align="right"><a href="api.zh.md"><img src="assets/lang-en.svg" alt="English · 切换到中文" height="34"></a></p>

<sub>[🏠 BetterPrompt](../README.md) › [📘 Docs](README.md) › API</sub>

# 🔌 Using it from another program

This page is for developers. The web page uses the same four addresses.

| | Address | Purpose | Needs an OpenAI key |
| :-: | --- | --- | :-: |
| ✂️ | `POST /api/optimize` | Shorten a prompt | No |
| 📋 | `GET /api/rules` | List all rules with id, name, level and description | No |
| 🎲 | `GET /api/generator/prompt` | Get a sample prompt | Only with `source=ai` |
| ⚖️ | `POST /api/compare` | Compare the answers to two prompts | Yes |

## ✂️ Shorten a prompt

```bash
curl -X POST http://localhost:8080/api/optimize \
  -H "Content-Type: application/json" \
  -d '{
    "prompt": "Hello! Could you please explain recursion? Thanks in advance!",
    "rules": { "fillerRemoval": { "enabled": true, "params": { "aggressiveness": 50 } } }
  }'
```

The answer, shortened here (the real one has one step for each of the 16 rules):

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

- ⚠️ A rule that is **missing** from `rules` counts as switched off.
- `status` is `done`, `skipped` or `error`.
- An empty prompt returns status 400.

### Settings

| Rule id | Setting | Default |
| --- | --- | --- |
| `fillerRemoval`, `chineseFillerRemoval` | `aggressiveness` | 50 |
| `semanticCompressor` | `compressionLevel` | 50 |
| `caseNormalizer` | `uppercaseRatioThreshold`, `minLetters` | 0.9, 8 |
| `duplicateSentenceRemover` | `caseInsensitive`, `keepFirst` | true, true |
| `duplicatePhraseReducer` | `maxPhraseLength`, `caseInsensitive` | 3, true |
| `sentenceBudget` | `maxSentences` | 3 |
| `lengthControl` | `maxWords` | 50 |

Strength runs from 0 to 100: up to 30 is LOW, up to 70 is MID, above that HIGH. The remaining rules have no settings; `GET /api/rules` lists their ids.

## 🎲 Get a sample prompt

`GET /api/generator/prompt?type=DEBUG&verbosity=LOW&source=template`

| Parameter | Values | Default |
| --- | --- | --- |
| `type` | `CODING` `EXPLAIN` `DEBUG` `WRITING` `COMPARE` | |
| `verbosity` | `LOW` `MEDIUM` `HIGH` | |
| `source` | `template` (built in) or `ai` (OpenAI) | `template` |

## ⚖️ Compare two prompts

Send `originalPrompt`, `optimizedPrompt`, `tokensBefore` and `tokensAfter`. You get both answers, three scores from 1 to 10 for each, a summary in Chinese, and `optimizationScore`: how much the quality per token changed, in percent.

| `optimizationScore` | `verdict` | Meaning |
| --- | --- | --- |
| 20 or more | 显著提升 | clearly better |
| 5 to 20 | 轻微提升 | slightly better |
| −5 to 5 | 无明显变化 | no real change |
| below −5 | 优化后变差 | worse |
