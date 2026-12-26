<p align="right"><a href="README.md"><img src="../docs/assets/lang-zh.svg" alt="中文 · Switch to English" height="34"></a></p>

<sub>[🏠 BetterPrompt](../README.zh.md) › 📊 benchmark</sub>

# 📊 真的能省 token 吗？

真实提问能省一点，废话多的文字能省很多。

<img src="../docs/assets/benchmark.zh.svg" alt="平均缩短：20 条中文提问 4.3%，4 条特意编写的英文样本 38%" width="100%">

| | 🀄 中文提问 | 🧪 编写的英文样本 |
| --- | --- | --- |
| 来源 | 16 条真实的学习提问，加上后来为测试引号补写的 4 条 | 4 段英文，专门为触发规则而写 |
| token 前 → 后 | 487 → 462 | 65 → 38 |
| 平均缩短 | **4.3%** | 38.0% |
| 单条最好成绩 | 32.1% | 55.6% |
| 能说明什么 | 在这类真实提问上大致能省多少 | 只说明规则能按预期触发 |

⚠️ 两组数字从不合在一起平均。专门为触发规则而写的样本，证明不了真实使用的效果。

**为什么真实提问省得这么少？** 它们本来就短，很少客套，而且大部分规则还只认识英文短语。2026 年 7 月第一次测量时是 0%。（[来龙去脉](../docs/journal/README.zh.md)）

## 📁 文件

| 文件 | 是什么 |
| --- | --- |
| `dataset/prompts.json` | 24 条样本，每条有 `id`、`source`（`real-zh` 或 `stress-en`）和 `prompt` |
| `results/` | 运行测试后出现，git 会忽略它 |

## ▶️ 自己跑一遍

```bash
./mvnw test -Dtest=BenchmarkHarness -Dbenchmark=true
```

几秒钟就能跑完，不需要密钥。它会写出给人看的 `results/benchmark-report.md` 和给程序用的 `results/benchmark-results.json`。上面的数字来自 2026 年 12 月 26 日的一次运行。

网页里的 Benchmark 页展示的是更早保存的一次结果，含 16 条真实提问（3.6%）。要更新它，把新的 `benchmark-results.json` 复制到 `src/main/resources/static/`。
