<p align="right"><a href="README.zh.md"><img src="../../docs/assets/lang-en.svg" alt="English · 切换到中文" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../README.md) › [💻 Source code](../README.md) › test</sub>

# 🧪 Tests

The tests run the program with known input and compare the result with what it should be. They need no internet connection and no key.

```bash
./mvnw test
```

| Folder (inside `java/…`) | What it checks |
| --- | --- |
| `optimizer/level1/`, `optimizer/level2/` | The rules, most with their own test file, including text that must stay unchanged |
| `optimizer/util/` | Cutting text into sentences, and protecting quotes and code (46 tests) |
| `optimizer/RuleEngineTest` | A failing rule does not stop the others |
| `api/`, `generator/`, `service/` | Faulty requests and the connection to OpenAI, with a stand-in instead of the real service |
| `benchmark/` | The [offline benchmark](../../benchmark/README.md). It only runs when asked |

➕ `benchmark/DefaultRuleConfigs` repeats the start settings of the web page. Change both together.
