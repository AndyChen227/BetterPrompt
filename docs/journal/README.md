<p align="right"><a href="README.zh.md"><img src="../assets/lang-en.svg" alt="English · 切换到中文" height="34"></a></p>

<sub>[🏠 BetterPrompt](../../README.md) › [📘 Docs](../README.md) › Development story</sub>

# 📓 Development story

From an empty folder in March 2026 to 16 rules and 135 tests in August.

```mermaid
timeline
    March : Empty project : First rules : Web page
    April : Quality Check : AI Generate : Real token counts
    May : Duplicates removed : Quotes and code protected
    June : Cleaner OpenAI code
    July : Offline test : First Chinese rule : New design
    August : Chinese sentences : Chinese quotation marks
```

## 💡 Four lessons

### 📉 Measure before you improve

By July I had 15 rules and felt good about them. Then I tested them on 16 real questions, all in Chinese. Saved: **0%**. Not one rule fired, because every word list was in English. Had I measured earlier, I would have noticed earlier. Chinese support has been the first priority since then.

### 🐛 A harmless quirk can become a bug

The old code dropped punctuation that stood alone. In English that hardly ever happens. When I added Chinese punctuation, `？！` became a common pair, and characters started to vanish. I first blamed the old code. Running it again showed that it had kept those characters: my change caused the loss. Now a test demands that cutting a text into sentences and joining them again gives back exactly the same text.

### 0️⃣ Zero can be a useful result

Version 1.9.1 fixed three real bugs. The benchmark went up, so I checked why, by running the new test questions on the old code. The numbers were identical: the fixes had contributed **nothing** to the score, and the rise came from the new questions alone. My first attempt at this check was wrong too, because the build tool had reused old files.

### 🔗 One change, three places

A new rule showed zero effect in the test. The rule was fine. I had added it to the program and to the web page but not to the test settings, where a missing rule counts as switched off. A new rule now follows a [three-place checklist](../../src/main/java/com/betterprompt/betterpromptbyandyy2/optimizer/README.md#-adding-a-rule).

## 🧭 Decisions and why

| Decision | Reason |
| --- | --- |
| Fixed rules instead of an AI | Free, instant, and every change can be explained |
| One class per rule | A rule can be added, tested or removed without touching the others |
| Separate rules for Chinese | Word lists and sentence structure differ too much to share |
| Real token counter instead of counting words | "Tokens saved" has to match what the AI service counts |
| Conflicts are reported, not solved | Only the author knows which request was meant |
| Real and made-up samples reported apart | Mixing them would make the result look better than it is |

## 📚 The original notes

The full development diary, feature list and first README (about 310 KB, partly Chinese) were condensed into these pages. The originals remain in the project history: [DEVLOG](https://github.com/AndyChen227/BetterPrompt/blob/59b2948/DEVLOG.md) · [FEATURES](https://github.com/AndyChen227/BetterPrompt/blob/59b2948/FEATURES.md) · [PRODUCT](https://github.com/AndyChen227/BetterPrompt/blob/59b2948/PRODUCT.md) · [README](https://github.com/AndyChen227/BetterPrompt/blob/59b2948/README.md)
