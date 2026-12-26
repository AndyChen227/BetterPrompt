<p align="right"><a href="README.zh.md"><img src="../docs/assets/lang-en.svg" alt="English · 切换到中文" height="34"></a></p>

<sub>[🏠 BetterPrompt](../README.md) › 📊 benchmark</sub>

# 📊 Does it really save tokens?

On real questions, a little. On text full of filler, a lot.

<img src="../docs/assets/benchmark.en.svg" alt="Average shortening: 4.3 percent on 20 Chinese questions, 38 percent on 4 made-up English samples" width="100%">

| | 🀄 Chinese questions | 🧪 Made-up English samples |
| --- | --- | --- |
| Source | 16 real study questions, plus 4 added later to try out quotation marks | 4 English texts written to trigger the rules |
| Tokens before → after | 487 → 462 | 65 → 38 |
| Average shortening | **4.3%** | 38.0% |
| Best single result | 32.1% | 55.6% |
| What it tells us | Roughly what to expect on real questions like these | Only that the rules fire as intended |

⚠️ The two groups are never averaged together. A sample written to trigger a rule proves nothing about real use.

**Why so little on real questions?** They are short and rarely polite, and most rules still know only English phrases. The first measurement, in July 2026, showed 0%. ([The story](../docs/journal/README.md))

## 📁 Files

| File | What it is |
| --- | --- |
| `dataset/prompts.json` | The 24 samples. Each has an `id`, a `source` (`real-zh` or `stress-en`) and the `prompt` |
| `results/` | Appears when you run the test. Git ignores it |

## ▶️ Run it yourself

```bash
./mvnw test -Dtest=BenchmarkHarness -Dbenchmark=true
```

It takes a few seconds, needs no key, and writes `results/benchmark-report.md` for people and `results/benchmark-results.json` for programs. The numbers above come from such a run on 26 December 2026.

The Benchmark page of the web app shows an older saved run with 16 real questions (3.6%). To update it, copy the new `benchmark-results.json` to `src/main/resources/static/`.
