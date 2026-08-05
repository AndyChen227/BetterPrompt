# BetterPrompt

![Java](https://img.shields.io/badge/Java-21-orange?style=flat-square&logo=java)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-brightgreen?style=flat-square&logo=springboot)
![Maven](https://img.shields.io/badge/Build-Maven-red?style=flat-square&logo=apachemaven)
![License](https://img.shields.io/badge/License-MIT-blue?style=flat-square)

> A systematic LLM prompt optimization engine with real-time pipeline visualization.

BetterPrompt is a portfolio project built to demonstrate algorithm design and software engineering architecture. It takes a raw, verbose prompt and runs it through a configurable multi-rule optimization pipeline — reducing token usage while preserving the semantic intent of the original input.

---

## Table of Contents

- [Background](#background)
- [Features](#features)
- [Architecture](#architecture)
- [Project Structure](#project-structure)
- [Optimization Pipeline](#optimization-pipeline)
- [API Reference](#api-reference)
- [Tech Stack](#tech-stack)
- [Getting Started](#getting-started)
- [Benchmark](#benchmark)
- [Roadmap](#roadmap)
- [Engineering Decisions](#engineering-decisions)

---

## Background

When people talk about "prompt optimization," they usually mean one of two things: make the answer shorter, or reduce API costs. BetterPrompt approaches it differently.

The core insight is that most prompts sent to LLMs carry significant **structural noise**: social greetings that the model ignores (`Hello! I hope you're doing well!`), verbose phrases that add words without adding meaning (`in order to` vs `to`), redundant closing remarks (`please let me know if you have any questions`), and formatting instructions that can be expressed in one character instead of twelve (`bullet points:` → `•`).

None of these affect the quality of the model's response — but they all consume tokens. At scale, that matters. More importantly, recognizing and removing them requires a systematic, rule-based approach rather than ad-hoc edits.

This project models the optimization process as a **configurable pipeline of discrete, composable rules**. Each rule has a single responsibility, produces an auditable diff of what it changed, and can be independently enabled, disabled, or tuned. The architecture is designed so that adding a new optimization rule requires changing exactly one file.

---

## Features

### Five-Page UI

**Page 1 — Input & Configuration**
- Paste or generate a prompt in the left column
- Configure which rules to run and at what aggressiveness level in the right column
- Shows all 16 rules; 14 start active, while Sentence Budget and Length Control require manual enabling
- Level 1 rules (input processing) are visually distinguished from Level 2 rules (output control)
- Real-time word count feedback on the prompt textarea

**Page 2 — Optimization Pipeline**
- Every rule in the pipeline produces a visible step card
- Each card shows: rule name, level, status (`done` / `skipped`), tokens before/after, and a list of specific changes made
- Side-by-side before/after text diff per step
- Token savings accumulate across steps

**Page 3 — Token Analysis**
- Plain-text side-by-side comparison of the original prompt and optimized prompt
- Aggregate compression statistics: original tokens, final tokens, compression rate
- Bar chart showing token savings broken down by rule
- Applied rules displayed as chips
- Page 3 focuses on token analysis, final output comparison, and the top-level action to run Quality Check
- Inline red/green diff highlighting was removed from Page 3 because it can be misleading for quoted text, repeated phrases, punctuation adjacency, and partial phrase replacements

**Page 4 — Quality Check**
- Side-by-side display of ChatGPT's responses to the original and optimized prompts
- Request validation returns clear JSON errors for missing/invalid fields or missing `OPENAI_API_KEY`
- Scoring JSON parsing uses Jackson `ObjectMapper` / `JsonNode` with safe score clamping
- Scoring requests use `temperature = 0.0` for more stable comparisons
- Three-dimension scoring: Relevance, Information Density, Clarity (each 1–10, strict rubric)
- Per-dimension progress bars with colour coding (green ≥7 / yellow ≥5 / red <5)
- Token Efficiency Gain: quantifies optimization as `(quality/token after − quality/token before) / efficiency before × 100%`
- Four-level verdict: 显著提升 (≥20%) / 轻微提升 (≥5%) / 无明显变化 (≥−5%) / 优化后变差 (<−5%)
- AI natural-language analysis: 3–5 sentence Chinese summary of what specifically changed across all three dimensions

**Page 5 — Benchmark**
- Read-only view of offline benchmark results produced by the `@Tag("benchmark")` harness
- Top row shows three summary cards: average compression rate, total tokens saved, and sample count
- Middle section renders a horizontal bar chart of per-rule contribution, sorted descending, drawn with the same vanilla-canvas routine used on Page 3
- Bottom section is a per-prompt table listing `id`, original tokens, final tokens, tokens saved, and compression rate; rows with `compressionRate < 0` are highlighted in the shared danger colour
- Data is fetched from the static file `/benchmark-results.json`; when the file is missing the page shows a friendly "尚无评测结果，请先运行 benchmark" message instead of erroring
- Page 5 is a standalone read-only view — it is always reachable from the top nav and does not require the sequential wizard on Pages 1–4 to be completed
- As of v1.8.3, results are grouped by language: each group (real-world Chinese `real-zh`, synthetic English stress `stress-en`) renders its own summary cards, per-rule chart, and collapsible per-prompt table. The synthetic English group carries a prominent "合成样本，用于验证规则触发，不代表真实场景表现" label so its numbers are never read as real-world performance. Per-prompt tables default to descending compression rate (changed rows first), de-emphasize zero-change rows in grey, keep negative rates in the danger colour, and are collapsed by default. Old non-grouped JSON still renders as a single group

### Prompt Generator

The built-in generator produces "dirty" prompts — intentionally verbose, polite, and filler-heavy — designed to give the optimizer meaningful input to work with. It covers:

- **5 task types**: `CODING`, `EXPLAIN`, `DEBUG`, `WRITING`, `COMPARE`
- **3 verbosity levels**: `LOW` (minimal filler), `MEDIUM` (greeting + closing + some verbose phrases), `HIGH` (stacked salutations, maximal noise)
- **3 variants per combination** = 45 total templates, selected randomly per call

### Optimization Rules

| # | Rule | Level | Configurable Parameter |
|---|------|-------|----------------------|
| 1 | Filler Removal | Level 1 | `aggressiveness` (LOW / MID / HIGH) |
| 2 | Chinese Filler Removal | Level 1 | `aggressiveness` (LOW / MID / HIGH) |
| 3 | Case Normalizer | Level 1 | `uppercaseRatioThreshold`, `minLetters` |
| 4 | Task Analyzer | Level 1 | — |
| 5 | Semantic Compressor | Level 1 | `compressionLevel` (LOW / MID / HIGH) |
| 6 | Structure Minimizer | Level 1 | — |
| 7 | Duplicate Sentence Remover | Level 1 | — |
| 8 | Duplicate Phrase Reducer | Level 1 | `maxPhraseLength`, `caseInsensitive` |
| 9 | Punctuation Normalizer | Level 1 | — |
| 10 | Number Normalizer | Level 1 | — |
| 11 | Output Format Deduplicator | Level 2 | — |
| 12 | Constraint Deduplicator | Level 2 | — |
| 13 | Instruction Conflict Detector | Level 2 | — |
| 14 | Sentence Budget | Level 2 | `maxSentences` (integer) |
| 15 | Length Control | Level 2 | `maxWords` (integer) |
| 16 | Format Control | Level 2 | — |

Current rule count: 16. Default active rules in the frontend: 14 of 16.

Sentence Budget and Length Control remain implemented and registered, but the frontend disables them by default because they are hard truncation rules. They still appear in the UI, are sent as `enabled=false` unless changed, and can be manually enabled when a user intentionally wants sentence-count or word-budget truncation.

### v1.6.2 — Core Stability Cleanup / 核心稳定性清理

v1.6.2 is a stability and maintainability patch, not a new user-facing feature release.

- Fixed TaskAnalyzer WRITING classification being caught by CODING broad keyword matching; `Write an email...` now resolves to WRITING.
- Added `RuleConfig.getDoubleParam(...)`; `CaseNormalizerRule` now uses it for `uppercaseRatioThreshold`.
- `RuleEngine` preserves rule-provided `StepResult.status` and only defaults blank status to `"done"`.
- Added `ProtectedTextProcessor.transformOutsideProtectedText(...)`; the old method remains as a compatibility wrapper.
- Focused regression tests were recorded for v1.6.2; v1.7.0 validation notes avoid claiming that the current shell can run standard `mvn -q test` directly.

### v1.7.0 — OpenAI Client Refactor + Quality Check Stability
v1.7.0 is an architecture and stability update, not a new user-facing feature release.

- Added `OpenAiChatClient` to centralize OpenAI Chat Completions calls.
- `AiPromptGenerator` and `QualityComparisonController` no longer maintain separate OpenAI HTTP helpers.
- OpenAI request / response handling now uses Jackson-based JSON serialization / parsing.
- Quality Check scoring uses `temperature = 0.0` to reduce scoring variance.
- API paths and frontend calling behavior remain unchanged.

### Pipeline Visualization

Every optimization run produces a full audit trail. The frontend renders each rule's execution as a step card showing exactly what text went in, what came out, which specific phrases were removed or replaced, and how many tokens were saved. This makes the pipeline transparent and debuggable.

Page 2 is the detailed audit trail: rule-level before/after cards, change logs, token deltas, and status are inspected there. Page 3 is a cleaner final summary view: it shows the original and optimized prompts as plain text side by side, plus token statistics, compression rate, applied-rule chips, the savings chart, and the Quality Check entry point. The previous inline red/green diff highlighting was removed from Page 3 to avoid misleading visual output for quoted text, repeated phrases, punctuation adjacency, and partial phrase replacements.

**Page 2 step-card diff logic** (`generateDiffBefore` / `generateDiffAfter` / `computeWordDiff`):
- Splits text with `\s+` while preserving the original tokens, including punctuation and casing
- Compares normalized token forms by trimming boundary punctuation and lowercasing values
- Uses an LCS dynamic-programming diff to produce `equal`, `delete`, and `insert` operations
- The Before view renders equal and deleted tokens; deleted tokens are wrapped in `<span class="diff-del">`
- The After view renders equal and inserted tokens; inserted tokens are wrapped in `<span class="diff-add">`
- This is used for Page 2 rule step cards, while Page 3 final comparison intentionally remains plain text

---

## Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                        Browser (SPA)                            │
│  ┌──────────┐   ┌─────────────────┐   ┌──────────────────────┐ │
│  │  Page 1  │   │     Page 2      │   │       Page 3         │ │
│  │  Input & │   │    Pipeline     │   │   Final Result &     │ │
│  │  Config  │   │ Visualization   │   │   Token Stats        │ │
│  └────┬─────┘   └────────┬────────┘   └──────────────────────┘ │
│       │                  │                                       │
│       │   app.js (state management, DOM, API calls)             │
└───────┼──────────────────┼───────────────────────────────────── ┘
        │                  │
        │ POST /api/optimize│ GET /api/rules
        │ GET /api/generator/prompt
        ▼                  ▼
┌───────────────────────────────────────────────────────────────── ┐
│                     Spring Boot (port 8080)                      │
│                                                                   │
│  ┌──────────────────────┐   ┌─────────────────────────────────┐  │
│  │  OptimizerController │   │  PromptGeneratorController      │  │
│  │  POST /api/optimize  │   │  GET /api/generator/prompt      │  │
│  │  GET  /api/rules     │   │                                 │  │
│  └──────────┬───────────┘   └─────────────┬───────────────────┘  │
│             │                             │                       │
│             ▼                             ▼                       │
│  ┌──────────────────────┐   ┌─────────────────────────────────┐  │
│  │      RuleEngine      │   │     TemplatePromptGenerator     │  │
│  │  (Chain of Resp.)    │   │     45 templates, 5 types       │  │
│  └──────────┬───────────┘   └─────────────────────────────────┘  │
│             │                                                      │
│             ▼  iterates List<Rule> in registered order            │
│  ┌──────────────────────────────────────────────────────────────┐ │
│  │                    RuleRegistryConfig                        │ │
│  │              (IoC — single source of rule order)             │ │
│  └──────────────────────────────────────────────────────────────┘ │
│             │                                                      │
│     ┌───────┴──────────────────────────────────┐                  │
│     │              Rule (interface)             │                  │
│     │  getRuleId / getRuleName / getRuleLevel   │                  │
│     │  apply(inputText, config) → StepResult   │                  │
│     └───────┬──────────────────────────────────┘                  │
│             │                                                      │
│   ┌─────────┴──────────────────────────────────────────────────┐  │
│   │  Level 1: 10 input-processing rules                        │  │
│   │  Level 2: 6 output-control / diagnostic rules              │  │
│   │  Full rule list and order are documented below.             │  │
│   └────────────────────────────────────────────────────────────┘  │
└────────────────────────────────────────────────────────────────── ┘
```

Level 2 execution order: `OutputFormatDeduplicatorRule → ConstraintDeduplicatorRule → InstructionConflictDetectorRule → SentenceBudgetRule → LengthControlRule → FormatControlRule`.

**Shared utility layer.** Two classes under `optimizer/util/` sit beside the rules rather than inside the pipeline. They are not `Rule` implementations, are not registered in `RuleRegistryConfig`, and have no frontend rule card — they are cross-cutting capabilities that individual rules depend on:

- `ProtectedTextProcessor` — decides which regions (fenced code blocks, inline code, quoted text) must be preserved byte-for-byte. Since v1.9.1 its quote delimiters are classified by whether the opening and closing marks differ rather than by language, so CJK quotation marks are recognized (see the Protected Text Safety Layer section)
- `SentenceSplitter` (v1.9.0) — decides where sentences end. It replaced five byte-identical copies of the inline regex `[^.!?]+[.!?]?` that were previously duplicated across `DuplicateSentenceRemoverRule`, `ConstraintDeduplicatorRule`, `OutputFormatDeduplicatorRule`, `InstructionConflictDetectorRule`, and `SentenceBudgetRule`. Its terminator set spans both languages (`.!?。！？；`), so extending sentence-splitting behaviour is a single-point change instead of five parallel edits

`SentenceSplitter` exposes two entry points and two predicates:

| Member | Purpose |
|--------|---------|
| `split(String)` | Verbatim split — each element keeps its original content, boundary whitespace, and terminators |
| `splitTrimmed(String)` | Split, strip boundary whitespace, drop blank sentences — the preprocessing every consuming rule needs |
| `isBoundaryWhitespace(char)` | The single definition of "what counts as boundary whitespace" (`Character.isWhitespace`) |
| `isTerminator(char)` | The single definition of "what counts as a sentence terminator" |
| `WHITESPACE` (v1.9.1) | `"\p{javaWhitespace}"` — the regex-layer spelling of the same definition as `isBoundaryWhitespace` |
| `TERMINATOR_CLASS` (v1.9.1) | `"[" + TERMINATORS + "]"` — the regex-layer spelling of the same set as `isTerminator` |

The two constants exist because v1.9.0 established the predicates as the single definition, but the rules' regex layer still spelled out `\s` and `[.!?]` inline — two layers free to diverge, and they had: Java's `\s` does not match the full-width space `U+3000` while `Character.isWhitespace` does. v1.9.1 wired the constants into the five language-neutral normalization points (`splitSentences` in `ConstraintDeduplicatorRule` / `InstructionConflictDetectorRule` / `OutputFormatDeduplicatorRule` / `SentenceBudgetRule`, and `normalizeSentence` in `DuplicateSentenceRemoverRule`) plus every regex in `ChineseFillerRemovalRule`. Three `split("\\s+")` call sites — `TokenCounter.wordCount`, `LengthControlRule`, and `DuplicatePhraseReducerRule` — were deliberately left alone: changing them moves complexity thresholds and truncation budgets, and since Chinese has no spaces, adding `U+3000` would not fix them anyway. Those need a word segmenter, not a wider character class.

`split(...)` holds a **lossless invariant**: `String.join("", split(text)).equals(text)`. Consecutive terminators are merged into the preceding sentence (`真的吗？！` survives intact) and a leading run of terminators forms its own segment. `splitTrimmed(...)` carries two written contracts: **(C1) no residue** — every returned element is non-empty and neither boundary character is whitespace; **(C2) strip only, never alter** — the stripped whitespace can be put back verbatim to reconstruct the original text character for character. Together they close both directions of "the split didn't conserve the input": C2 blocks loss, C1 blocks duplication.

Some rules are diagnostic rather than destructive. `InstructionConflictDetectorRule` does not modify the prompt and always reports `tokensSaved = 0`, but it adds safety and interpretability by surfacing conflicting output requirements in the pipeline step changes.

### Design Patterns

**Strategy Pattern — `Rule` interface**

Every optimization rule implements the same `Rule` interface:

```java
public interface Rule {
    String getRuleId();
    String getRuleName();
    String getRuleLevel();
    String getDescription();
    StepResult apply(String inputText, RuleConfig config);
}
```

Each rule is a fully encapsulated strategy. The engine does not need to know how any individual rule works — it just calls `apply()` and collects the result. New rules can be added without touching any existing class.

**Chain of Responsibility — `RuleEngine`**

`RuleEngine` iterates the registered `List<Rule>` in order. The output of each successful rule becomes the input of the next. If a rule is disabled, the engine passes the text through unchanged and marks the step as `skipped`. If a rule returns a non-blank `StepResult.status`, the engine preserves it; otherwise it defaults the step to `done`. If a single rule throws, the engine records a `status="error"` `StepResult`, keeps the current text unchanged, and continues with the remaining rules. The chain produces a complete audit trail of `StepResult` objects, one per rule.

**Registry / IoC — `RuleRegistryConfig`**

Rule registration and execution order live in a single `@Configuration` class that returns a `List<Rule>` Spring bean. This is the only file that needs to be edited to add, remove, or reorder a rule. No controller, engine, or test code changes are required.

---

## Project Structure

```
BetterPromptByAndyy2.0/
├── pom.xml                                         # Maven build config (Java 21, Spring Boot 3.5)
├── mvnw / mvnw.cmd                                 # Maven wrapper scripts
│
└── src/
    ├── main/
    │   ├── java/com/betterprompt/betterpromptbyandyy2/
    │   │   │
    │   │   ├── Application.java                    # Spring Boot entry point (@SpringBootApplication)
    │   │   │
    │   │   ├── api/
    │   │   │   └── OptimizerController.java        # POST /api/optimize, GET /api/rules
    │   │   │
    │   │   ├── config/
    │   │   │   └── RuleRegistryConfig.java         # Rule registration & execution order (single source of truth)
    │   │   │
    │   │   ├── generator/
    │   │   │   ├── AiPromptGenerator.java          # OpenAI gpt-4o-mini prompt generator
    │   │   │   ├── PromptGeneratorController.java  # GET /api/generator/prompt
    │   │   │   ├── PromptTemplate.java             # Value object for template metadata
    │   │   │   └── TemplatePromptGenerator.java    # 45 templates (5 types × 3 verbosity × 3 variants)
    │   │   │
    │   │   ├── service/
    │   │   │   └── OpenAiChatClient.java           # Shared OpenAI Chat Completions client
    │   │   │
    │   │   ├── model/
    │   │   │   ├── OptimizationRequest.java        # API request DTO { prompt, rules }
    │   │   │   ├── OptimizationResult.java         # API response DTO { steps, finalPrompt, tokenStats }
    │   │   │   ├── RuleConfig.java                 # Per-rule config { enabled, params }
    │   │   │   └── StepResult.java                 # Per-rule result { before, after, changes, status }
    │   │   │
    │   │   └── optimizer/
    │   │       ├── Rule.java                       # Rule interface (Strategy pattern)
    │   │       ├── RuleEngine.java                 # Pipeline executor (Chain of Responsibility)
    │   │       ├── TokenCounter.java               # jtokkit o200k_base BPE token counter
    │   │       ├── util/
    │   │       │   ├── ProtectedTextProcessor.java # Protect fenced code blocks, inline code, and quoted text
    │   │       │   └── SentenceSplitter.java       # Shared bilingual sentence splitter (`.!?。！？；`), lossless split invariant
    │   │       │
    │   │       ├── level1/                         # Input Processing Rules
    │   │       │   ├── FillerRemovalRule.java      # Remove greetings, openers, mid-text fillers, and closing remarks
    │   │       │   ├── ChineseFillerRemovalRule.java # Remove Chinese social filler (self-deprecation, openers, thanks, polite prefixes, polite shells); no-op on non-Chinese input
    │   │       │   ├── CaseNormalizerRule.java     # Conservative all-uppercase prompt normalization
    │   │       │   ├── TaskAnalyzerRule.java       # Classify task type and complexity
    │   │       │   ├── SemanticCompressorRule.java # Verbose-phrase → concise substitutions
    │   │       │   ├── StructureMinimizerRule.java # Whitespace and blank-line normalization
    │   │       │   ├── DuplicateSentenceRemoverRule.java # Remove fully duplicated complete sentences
    │   │       │   ├── DuplicatePhraseReducerRule.java # Remove consecutive duplicated short phrases
    │   │       │   ├── PunctuationNormalizerRule.java # Repeated punctuation normalization
    │   │       │   └── NumberNormalizerRule.java   # Written numbers → Arabic numerals
    │   │       │
    │   │       └── level2/                         # Output Control Rules
    │   │           ├── OutputFormatDeduplicatorRule.java # Remove repeated output-format instructions
    │   │           ├── ConstraintDeduplicatorRule.java # Remove repeated output-constraint instructions
    │   │           ├── InstructionConflictDetectorRule.java # Detect conflicting output instructions
    │   │           ├── SentenceBudgetRule.java     # Sentence-count limit
    │   │           ├── LengthControlRule.java      # Hard word-count truncation
    │   │           └── FormatControlRule.java      # Verbose format instructions → symbols
    │   │
    │   └── resources/
    │       ├── application.properties              # Port, app name, OpenAI API config
    │       └── static/
    │           ├── index.html                      # 4-page SPA shell
    │           ├── style.css                       # Material Design styles (pure CSS)
    │           └── app.js                          # UI state management, DOM, API calls
    │
    └── test/
        └── java/.../ApplicationTests.java          # Spring context load test
```

Project structure note: `src/main/java/com/betterprompt/betterpromptbyandyy2/optimizer/level2/ConstraintDeduplicatorRule.java` implements Level 2 constraint deduplication, and `src/main/java/com/betterprompt/betterpromptbyandyy2/optimizer/level2/InstructionConflictDetectorRule.java` implements Level 2 conflict diagnostics.

---

## Optimization Pipeline

### Level 1 — Input Processing

These rules run first and operate on the raw input prompt. Their job is to strip noise before any output-control rules see the text.

---

#### 1. Filler Removal

Removes social filler from prompts across all positions: greetings at the start, polite openers, mid-text filler words, and closing remarks at the end. Controlled by the `aggressiveness` parameter, mapped to three tiers:

Skips Markdown fenced code blocks, inline code, and quoted text through `ProtectedTextProcessor`, so quoted examples such as `"thanks in advance"` remain unchanged while filler outside protected regions can still be removed.

| Tier | Range | Opening removed | Closing remarks removed |
|------|-------|-----------------|------------------------|
| LOW  | 0–30  | `hello`, `hi`, `hey`, `good morning/afternoon/evening` | "I hope this helps", "thanks in advance", "thank you for your time" |
| MID  | 31–70 | LOW + `please`, `could you`, `can you`, `would you`, `I need you to`, `I was hoping you could` | LOW + "please let me know", "feel free to ask", "don't hesitate", "let me know if you have any questions", "if you have any questions" |
| HIGH | 71–100 | MID + `I was wondering if`, `I'd like you to`, `I am reaching out because` + mid-text fillers: `basically`, `essentially`, `literally`, `actually` | MID + "looking forward to your response", "best regards", "kind regards", "hope that makes sense" |

The change log records every specific removal, e.g.:
```
[aggressiveness=HIGH] 删除强寒暄: 'Hello!'
[aggressiveness=HIGH] 删除 filler 词: 'basically'
[aggressiveness=HIGH] 删除结尾套话: 'Best regards!'
```

---

#### 2. Chinese Filler Removal

The first Chinese rule in the pipeline. A dedicated Level 1 rule, deliberately separate from the English `FillerRemovalRule` — vocabularies, sentence-splitting characters, and tokenization all differ between the two languages, so mixing them into one class would just build a bilingual grab-bag.

The rule begins with a language gate: it scans for CJK characters in the `一-鿿` range and returns the input unchanged when no Chinese is present, so pure-English prompts pass through untouched (the change log records `未检测到中文,跳过`). When Chinese is present, the `aggressiveness` parameter maps to LOW / MID / HIGH tiers that cumulatively remove Chinese social filler.

Skips Markdown fenced code blocks, inline code, and quoted text through the shared `ProtectedTextProcessor`, so quoted Chinese examples such as `"你可以解释吗"` are preserved while filler outside protected regions can still be removed.

| Tier | Range | What is removed |
|------|-------|-----------------|
| LOW  | 0–30  | Standalone self-deprecation (`我是一个愚蠢的学生`, `我比较笨`), independent openers (`我有一个问题`, `我想问一下`, `我想请教一下`, `请问一下`), closing thanks (`谢谢`, `谢谢啦`, `多谢`, `辛苦了`, `拜托了`, `麻烦你了`, `麻烦了`) |
| MID  | 31–70 | LOW + sentence-initial polite prefixes (`请`, `麻烦`, `劳驾`, `帮我`) — only stripped at clause boundaries; `麻烦(?!你?了)` uses negative lookahead to avoid eating the `麻烦你了` / `麻烦了` closings, which the LOW tier removes as whole phrases |
| HIGH | 71–100 | MID + polite-shell unwrapping (`你可以X吗`, `可以X吗`, `你知道X吗`, `能不能X`, `你能X`) — drops the outer shell and keeps the real request `X` |

**Absolute do-not-delete list.** Even when a matched phrase looks like filler, the rule refuses to remove it when it overlaps with any of the following semantic or instructional phrases — a "prefer to under-delete over to mis-delete" policy: `我不会`, `我不太懂`, `我对这个知识点完全不熟悉`, `我学的是...`, `不要给我答案`, `先不要给我思路和代码`, `提示我一下`, `先自己想一想`, `配合图片`, `一步一步`, `给我思路和公式`. All current deletion patterns are literal phrases with no overlap, so the check is currently a no-op — kept as a safety net for future pattern additions.

Change-log format follows the existing FillerRemoval style, e.g.:
```
[aggressiveness=MID] 删除自谦: '我是一个愚蠢的学生'
[aggressiveness=MID] 删除独立开场: '我想问一下'
[aggressiveness=MID] 删除礼貌前缀: '请'
[aggressiveness=MID] 删除结尾客套: '谢谢'
[aggressiveness=HIGH] 拆除礼貌壳: '你可以解释递归吗' → '解释递归'
```

Benchmark result (v1.8.1): on 16 real-world Chinese prompts, average compression rate rose from the v1.8.0 baseline of 0.0% to **3.6%**. Chinese Filler Removal triggered on 3/16 prompts, saved ~5 tokens per trigger, and reached 32.1% on the single best prompt. These are honest numbers on real Chinese input — real Chinese prompts are inherently more concise than the English stress samples that hit 22.1%, so the ceiling for Chinese optimization is naturally lower.

Current execution order: `FillerRemovalRule → ChineseFillerRemovalRule → CaseNormalizerRule → TaskAnalyzerRule`. The two filler rules are separated by their language gates and never fight for the same input.

---

#### 3. Case Normalizer

Conservatively normalizes clearly all-uppercase prompts into sentence case before task analysis. It only triggers when the uppercase-letter ratio is high enough, with a default threshold of `0.9`, to avoid rewriting normal mixed-case prompts.

Skips Markdown fenced code blocks, inline code, and quoted text through `ProtectedTextProcessor`.

Current execution order: `FillerRemovalRule → ChineseFillerRemovalRule → CaseNormalizerRule → TaskAnalyzerRule`.

---

#### 4. Task Analyzer

Classifies the prompt by task type and complexity. The analysis is recorded in the step changes for visibility/debugging; the rule does not modify the prompt text and does not append metadata tags.

**Task classification** — keyword matching in priority order:

| Priority | Task Type | Example keywords |
|----------|-----------|-----------------|
| 1 (highest) | DEBUG | `bug`, `error`, `fix`, `debug`, `issue`, `crash`, `exception` |
| 2 | CODING | `write`, `code`, `implement`, `function`, `class`, `algorithm` |
| 3 | EXPLAIN | `explain`, `what is`, `how does`, `describe`, `summarize` |
| 4 | WRITING | `write`, `draft`, `essay`, `email`, `article`, `blog` |
| 5 (lowest) | COMPARE | `compare`, `difference`, `vs`, `versus`, `pros and cons` |

**Complexity classification** — based on word count:

| Complexity | Word count |
|-----------|-----------|
| LOW | < 15 words |
| MEDIUM | 15–40 words |
| HIGH | > 40 words |

Output text remains unchanged by this rule.

---

#### 5. Semantic Compressor

Replaces verbose multi-word phrases with shorter semantic equivalents. Uses a tiered substitution table controlled by the `compressionLevel` parameter.

Skips Markdown fenced code blocks, inline code, and quoted text through `ProtectedTextProcessor`.

| Tier | Range | Substitution pairs |
|------|-------|--------------------|
| LOW  | 0–30  | 8 safe substitutions |
| MID  | 31–70 | 19 total substitutions |
| HIGH | 71–100 | 29 total substitutions |

**Sample substitutions (cumulative by tier):**

| Verbose phrase | Concise replacement | Tier |
|----------------|--------------------|----|
| `in order to` | `to` | LOW |
| `due to the fact that` | `because` | LOW |
| `at this point in time` | `now` | LOW |
| `in the event that` | `if` | LOW |
| `make a decision` | `decide` | MID |
| `take into consideration` | `consider` | MID |
| `come to the conclusion` | `conclude` | MID |
| `has the ability to` | `can` | HIGH |
| `is able to` | `can` | HIGH |
| `in spite of the fact that` | `although` | HIGH |

---

#### 6. Structure Minimizer

Normalizes whitespace and blank lines — purely structural, no semantic content is changed.

Skips Markdown fenced code blocks, inline code, and quoted text through `ProtectedTextProcessor`.

Four operations applied in sequence:

1. Trim trailing whitespace from every line
2. Collapse runs of 3 or more consecutive blank lines into a single blank line
3. Collapse multiple consecutive spaces into a single space
4. Strip leading and trailing whitespace from the full text

---

#### 7. Duplicate Sentence Remover

Removes fully duplicated sentences while keeping the first occurrence. This reduces repeated token usage without changing the user's intended meaning. The first implementation handles exact duplicates after simple normalization.

Chinese support (v1.9.0): sentence splitting now goes through the shared `SentenceSplitter`, whose terminator set covers `。！？；` as well as ASCII `.!?`. Before this, an entire Chinese paragraph counted as a single sentence, the `sentences.size() <= 1` guard short-circuited, and the rule was a complete no-op on Chinese input — duplicated Chinese sentences were not merely missed, they were structurally invisible.

Skips Markdown fenced code blocks, inline code, and quoted text through `ProtectedTextProcessor`.

Current execution order: `StructureMinimizerRule → DuplicateSentenceRemoverRule → PunctuationNormalizerRule`.

---

#### 8. Duplicate Phrase Reducer

Removes consecutive duplicated words or short phrases inside a sentence. The first implementation handles exact adjacent duplicates up to trigrams, such as `simple simple` or `step by step step by step`, without attempting semantic similarity.

Skips Markdown fenced code blocks, inline code, and quoted text through `ProtectedTextProcessor`.

Current execution order: `DuplicateSentenceRemoverRule → DuplicatePhraseReducerRule → PunctuationNormalizerRule`.

---

#### 9. Punctuation Normalizer

Compresses repeated punctuation and normalises ellipses. Three operations applied in sequence:

1. Collapse two or more consecutive exclamation marks → single `!` (e.g. `!!!` → `!`)
2. Collapse two or more consecutive question marks → single `?` (e.g. `??` → `?`)
3. Normalise four or more consecutive periods → standard ellipsis `...` (e.g. `....` → `...`)

Example: `"Is this right?? Sure!! Let me think...."` → `"Is this right? Sure! Let me think..."`

Skips Markdown fenced code blocks, inline code, and quoted text through `ProtectedTextProcessor`.

---

#### 10. Number Normalizer

Converts written English numbers and percentages to their Arabic numeral equivalents using a full place-value parser.

Two-phase processing (percent phrases first, then plain numbers):

| Written form | Converted form |
|---|---|
| `two hundred and fifty three` | `253` |
| `one million two hundred thousand` | `1200000` |
| `fifty percent` | `50%` |
| `seventy five percentage` | `75%` |

The parser supports ones (zero–nineteen), tens (twenty–ninety), and scale words (hundred, thousand, million) in arbitrary combination.

Skips Markdown fenced code blocks, inline code, and quoted text through `ProtectedTextProcessor`.

#### Protected Text Safety Layer

`ProtectedTextProcessor` is a shared safety utility used by the high-risk text transformation rules, including the protected Level 1 path, `FormatControlRule`, `ConstraintDeduplicatorRule`, and `InstructionConflictDetectorRule`. It is not a frontend-visible rule card and not an independent pipeline rule.

Current scope: fenced code blocks using triple backticks, inline code wrapped in single backticks, and quoted text. Quoted text protection covers straight double quotes, straight single quotes, curly double quotes, curly single quotes, and — since v1.9.1 — the CJK quotation marks `「」`, `『』`, and `《》`. These protected regions are preserved byte-for-byte while normal natural-language text outside those regions can still be optimized.

Quoted text protection prevents optimization rules from modifying user-provided quoted examples, source sentences, or quoted phrases. It supports simple escaped quotes, avoids treating apostrophes in words such as `Don't` as quote delimiters, and deliberately leaves unclosed quotes unprotected so later normal text is not swallowed by a mistaken protected region. This is a safety-layer upgrade, not a separate optimization rule.

**Quote classification (v1.9.1).** Delimiters are split by whether the opening and closing marks are the *same character*, not by language:

| Class | Delimiters | Boundary check |
|-------|-----------|----------------|
| A — unambiguous pairs | `「」` `『』` `《》` `“”` | Skipped entirely. The character itself already says whether it opens or closes, so a boundary heuristic adds no information and can only reject valid pairs |
| B — same-character pairs | `"` `'` `‘’` | Boundary heuristic retained, with the allow-list widened to CJK ideographs, CJK punctuation, and full-width characters |

`‘’` is the deliberate exception in class B: `’` doubles as an apostrophe in English (`don't`, `isn't`), so treating it as an unambiguous closer would end the quote in `I said ‘it isn't so’` at `isn'`.

Class A uses **nearest-match pairing**: if the scanner meets the same opening mark again before finding a closer, it resets the start to the newer position. First-match pairing would let one mistyped opening mark pair with a distant closer and silently mark everything in between as protected — a single typo would make the rest of the prompt immune to every rule, with no visible signal.

Current protected rules: `FillerRemovalRule`, `CaseNormalizerRule`, `StructureMinimizerRule`, `DuplicateSentenceRemoverRule`, `DuplicatePhraseReducerRule`, `PunctuationNormalizerRule`, `NumberNormalizerRule`, `SemanticCompressorRule`, `FormatControlRule`, `ConstraintDeduplicatorRule`, and `InstructionConflictDetectorRule`.

Out of scope: Markdown tables, JSON-like blocks outside fenced code, and custom delimiters.

---

### Level 2 — Output Control

These rules apply after the input has been cleaned and compressed. They enforce hard limits and format constraints.

---

#### 11. Output Format Deduplicator

Removes repeated output-format instructions while keeping the first instruction for each format type. Supported first-version format types are bullet list, numbered list, table, JSON, Markdown, and code block.

Example: `Explain recursion. Please use bullet points. Answer as a list. Give me bullet points.` → `Explain recursion. Please use bullet points.`

Chinese support (v1.9.0): sentence splitting goes through the shared `SentenceSplitter`, so Chinese format instructions are now split into individual sentences instead of collapsing into one — the rule went from a complete no-op on Chinese input to being able to deduplicate. Note the caveat below: `FORMAT_PATTERNS` is still an English-only word list.

Skips Markdown fenced code blocks, inline code, and quoted text through `ProtectedTextProcessor`.

Current execution order: `OutputFormatDeduplicatorRule → ConstraintDeduplicatorRule → InstructionConflictDetectorRule → SentenceBudgetRule → LengthControlRule → FormatControlRule`.

---

#### 12. Constraint Deduplicator

Removes repeated output-constraint instructions while keeping the first sentence for each constraint type. Supported first-version constraint types are concise, detailed, step-by-step, simple, and examples.

Example: `Explain recursion. Be concise. Keep it short. Make the answer brief. Give examples. Include examples. Explain step by step. Show each step.` → `Explain recursion. Be concise. Give examples. Explain step by step.`

Chinese support (v1.9.0): sentence splitting goes through the shared `SentenceSplitter`, so a Chinese constraint paragraph is split into real sentences instead of being treated as a single one. Note the caveat below: `CONSTRAINT_PATTERNS` is still an English-only word list.

Skips Markdown fenced code blocks, inline code, and quoted text through `ProtectedTextProcessor`.

This rule does not resolve conflicts such as concise vs detailed; conflict handling remains future work.

---

#### 13. Instruction Conflict Detector

Detects potentially conflicting output instructions without rewriting or deleting anything in the first version. It reports conflicts in the pipeline step changes while keeping `outputText` exactly equal to `inputText` and `tokensSaved = 0`.

Supported first-version conflict pairs:

| Conflict pair | Example |
|---------------|---------|
| `CONCISE` vs `DETAILED` | `Be concise. Give a detailed explanation.` |
| `ONE_SENTENCE` vs `STEP_BY_STEP` | `Answer in 1 sentence. Explain step by step.` |
| `JSON` vs `MARKDOWN` | `Respond in JSON. Use Markdown format.` |

Skips Markdown fenced code blocks, inline code, and quoted text through `ProtectedTextProcessor`, so diagnostic matches inside protected regions do not trigger conflicts.

Chinese support (v1.9.0): wiring this rule to `SentenceSplitter` does **not** change which conflicts are detected — it changes the quality of the evidence. The reported quote narrows from "the whole paragraph" to the exact sentence that matched. The rule's detect-only contract (`outputText == inputText`, `tokensSaved = 0`) is explicitly asserted in the tests to confirm the refactor did not break it.

---

#### 14. Sentence Budget

Limits the prompt by maximum sentence count before word-budget truncation. If the prompt exceeds `maxSentences` (default: 3), it keeps the first N complete sentences and appends an ellipsis. This rule runs before Length Control.

Chinese support (v1.9.0): this rule previously counted an entire Chinese paragraph as one sentence, so it could never trigger truncation on Chinese input at all. It now splits through `SentenceSplitter` and works as intended. The same version also collapsed a *second*, unrelated ASCII-only terminator check inside this class: the ellipsis-joining branch used a hand-written `endsWith(".") || endsWith("?") || endsWith("!")`, which has been replaced by `SentenceSplitter.isTerminator`. Truncated Chinese output no longer renders as `第三句。...` while English renders as `Third. ...` — one rule, one terminator definition, consistent shape in both languages.

Frontend default: disabled. Enable it manually when intentional sentence-count truncation is desired. The current backend implementation remains a simple hard truncation rule and is not yet protected-text-aware.

---

#### 15. Length Control

Acts as the final hard word-budget guard. If the prompt still exceeds `maxWords` (default: 50) after earlier optimization rules, it truncates the text at a word boundary and appends `...`.

Frontend default: disabled. Enable it manually when intentional word-budget truncation is desired. The current backend implementation remains a simple hard truncation rule and is not yet protected-text-aware.

---

#### 16. Format Control

Replaces verbose, human-readable formatting instructions with their compact symbol equivalents. Markdown fenced code blocks, inline code, and quoted text are skipped through `ProtectedTextProcessor`, so format strings inside protected regions remain unchanged.

| Verbose instruction | Compact replacement |
|---------------------|---------------------|
| `bullet points:` | `•` |
| `numbered list:` | `1.` |
| `in bold:` | `**` |
| `underline:` | `_` |

---

### Known limitation — sentence splitting is necessary, not sufficient

v1.9.0 gave five rules the ability to split Chinese text into real sentences. It did not give them the ability to *recognize* Chinese instructions. `FORMAT_PATTERNS`, `CONSTRAINT_PATTERNS`, and `INSTRUCTION_PATTERNS` are still English-only word lists, so a correctly split Chinese sentence still matches nothing and recall on pure-Chinese input remains 0. This is the largest remaining gap after the `SentenceSplitter` work and is the next version's main target; see the risk table in `DEVLOG.md`.

Two related gaps recorded here previously were closed in v1.9.1: `ProtectedTextProcessor` now recognizes the CJK quotation marks (`「」`, `『』`, `《》`), and the `replaceAll("\\s+", " ")` normalization inside the five language-neutral rules now uses `SentenceSplitter.WHITESPACE`, which is the same definition as `isBoundaryWhitespace`. Three `split("\\s+")` sites remain by design (`TokenCounter.wordCount`, `LengthControlRule`, `DuplicatePhraseReducerRule`) — they need a word segmenter rather than a wider whitespace class.

Note on measurement: v1.9.1's correctness fixes contributed **exactly zero** to the benchmark, verified by an A/B run (see the Benchmark section). Across the 20 real Chinese samples, neither the Chinese-quote protection path nor the full-width-terminator deduplication path fires even once, so the current dataset cannot demonstrate these fixes at all.

---

## API Reference

### POST /api/optimize

Run the full optimization pipeline on a prompt.

**Request body:**

```json
{
  "prompt": "Hello! I was hoping you could please help me write a Python function to sort a list. Thanks in advance!",
  "rules": {
    "fillerRemoval": {
      "enabled": true,
      "params": { "aggressiveness": 85 }
    },
    "taskAnalyzer": {
      "enabled": true,
      "params": {}
    },
    "semanticCompressor": {
      "enabled": true,
      "params": { "compressionLevel": 50 }
    },
    "structureMinimizer": {
      "enabled": true,
      "params": {}
    },
    "outputFormatDeduplicator": {
      "enabled": true,
      "params": {}
    },
    "constraintDeduplicator": {
      "enabled": true,
      "params": {}
    },
    "instructionConflictDetector": {
      "enabled": true,
      "params": {}
    },
    "lengthControl": {
      "enabled": true,
      "params": { "maxWords": 50 }
    },
    "formatControl": {
      "enabled": true,
      "params": {}
    }
  }
}
```

**Response:**

```json
{
  "steps": [
    {
      "ruleName": "Input Cleaner",
      "ruleLevel": "Level 1",
      "inputText": "Hello! I was hoping you could please help me write a Python function to sort a list. Thanks in advance!",
      "outputText": "write a Python function to sort a list. Thanks in advance!",
      "tokensBefore": 20,
      "tokensAfter": 12,
      "tokensSaved": 8,
      "changes": [
        "[aggressiveness=HIGH] Removed filler opener: 'Hello!'",
        "[aggressiveness=HIGH] Removed filler opener: 'I was hoping you could please help me'"
      ],
      "status": "done"
    },
    {
      "ruleName": "Task Analyzer",
      "ruleLevel": "Level 1",
      "inputText": "write a Python function to sort a list. Thanks in advance!",
      "outputText": "write a Python function to sort a list. Thanks in advance!",
      "tokensBefore": 12,
      "tokensAfter": 12,
      "tokensSaved": 0,
      "changes": ["Detected task type: CODING", "Detected complexity: LOW"],
      "status": "done"
    }
  ],
  "finalPrompt": "Write a Python function to sort a list.",
  "tokenStats": {
    "original": 20,
    "final": 12,
    "compressionRate": 40.0,
    "byRule": {
      "Input Cleaner": 8,
        "Task Analyzer": 0,
      "Semantic Compressor": 2,
      "Structure Minimizer": 0,
      "Output Format Deduplicator": 0,
      "Constraint Deduplicator": 0,
      "Instruction Conflict Detector": 0,
      "Sentence Budget": 0,
      "Length Control": 0,
      "Format Control": 0,
      "Redundancy Suppressor": 3
    }
  }
}
```

---

### POST /api/compare

Run a quality comparison between the original and optimized prompt by querying GPT-4o-mini for both answers, scoring them across three dimensions, and computing the token efficiency gain.

**Request body:**

```json
{
  "originalPrompt":  "Hello! Could you please help me understand what recursion is?",
  "optimizedPrompt": "Explain recursion.",
  "tokensBefore":    13,
  "tokensAfter":     3
}
```

**Response:**

```json
{
  "originalPrompt":       "Hello! Could you please help me understand what recursion is?",
  "optimizedPrompt":      "Explain recursion.",
  "originalAnswer":       "Recursion is when a function calls itself...",
  "optimizedAnswer":      "Recursion is a technique where a function calls itself to solve a smaller version of the same problem...",
  "originalScore":        7,
  "optimizedScore":       8,
  "relevanceScoreBefore": 7,
  "relevanceScoreAfter":  8,
  "densityScoreBefore":   6,
  "densityScoreAfter":    8,
  "clarityScoreBefore":   7,
  "clarityScoreAfter":    7,
  "naturalSummary":       "优化后的 prompt 更加简洁直接，切题性从 7 分提升到 8 分，因为去掉了礼貌用语后模型直接回答核心概念。信息密度提升明显，冗余铺垫减少后每句话都在传递有效信息。表达清晰度保持不变，两个回答的逻辑结构相近。综合来看这次优化是值得的，用更少的 token 换来了更聚焦的回答。",
  "tokensBefore":         13,
  "tokensAfter":          3,
  "optimizationScore":    136.75,
  "verdict":              "显著提升"
}
```

**Field reference:**

| Field | Type | Description |
|-------|------|-------------|
| `originalScore` / `optimizedScore` | `int` | Average of the three dimension scores, rounded |
| `relevanceScoreBefore/After` | `int` | Relevance dimension (1–10) |
| `densityScoreBefore/After` | `int` | Information density dimension (1–10) |
| `clarityScoreBefore/After` | `int` | Clarity dimension (1–10) |
| `naturalSummary` | `String` | 3–5 sentence Chinese analysis from the model |
| `optimizationScore` | `double` | Token efficiency gain (%) — positive = more quality per token |
| `verdict` | `String` | 显著提升 / 轻微提升 / 无明显变化 / 优化后变差 |

---

### GET /api/rules

Returns metadata for all registered rules in pipeline order.

**Response:**

```json
[
  {
    "id": "fillerRemoval",
    "name": "Filler Removal",
    "level": "Level 1",
    "description": "Removes greetings, polite openers, mid-text fillers, and closing remarks"
  },
  {
    "id": "chineseFillerRemoval",
    "name": "Chinese Filler Removal",
    "level": "Level 1",
    "description": "Removes Chinese social filler (self-deprecation, openers, thanks, polite prefixes, polite shells); no-op on non-Chinese input"
  },
  {
    "id": "caseNormalizer",
    "name": "Case Normalizer",
    "level": "Level 1",
    "description": "Normalizes clearly all-uppercase prompts into sentence case"
  },
  {
    "id": "taskAnalyzer",
    "name": "Task Analyzer",
    "level": "Level 1",
    "description": "Classifies task type and complexity without modifying the prompt"
  },
  {
    "id": "semanticCompressor",
    "name": "Semantic Compressor",
    "level": "Level 1",
    "description": "Replaces verbose phrases with concise equivalents"
  },
  {
    "id": "structureMinimizer",
    "name": "Structure Minimizer",
    "level": "Level 1",
    "description": "Normalizes whitespace and blank lines"
  },
  {
    "id": "duplicateSentenceRemover",
    "name": "Duplicate Sentence Remover",
    "level": "Level 1",
    "description": "Removes fully duplicated sentences from the prompt"
  },
  {
    "id": "duplicatePhraseReducer",
    "name": "Duplicate Phrase Reducer",
    "level": "Level 1",
    "description": "Removes consecutive duplicated words or short phrases"
  },
  {
    "id": "punctuationNormalizer",
    "name": "Punctuation Normalizer",
    "level": "Level 1",
    "description": "Removes repeated punctuation and normalises ellipses"
  },
  {
    "id": "numberNormalizer",
    "name": "Number Normalizer",
    "level": "Level 1",
    "description": "Converts written English numbers to Arabic numerals"
  },
  {
    "id": "outputFormatDeduplicator",
    "name": "Output Format Deduplicator",
    "level": "Level 2",
    "description": "Removes repeated output-format instructions while keeping the first one"
  },
  {
    "id": "constraintDeduplicator",
    "name": "Constraint Deduplicator",
    "level": "Level 2",
    "description": "Removes repeated output constraints while keeping the first one"
  },
  {
    "id": "instructionConflictDetector",
    "name": "Instruction Conflict Detector",
    "level": "Level 2",
    "description": "Detects potentially conflicting output instructions without modifying the prompt"
  },
  {
    "id": "sentenceBudget",
    "name": "Sentence Budget",
    "level": "Level 2",
    "description": "Limits prompt length by sentence count before word truncation"
  },
  {
    "id": "lengthControl",
    "name": "Length Control",
    "level": "Level 2",
    "description": "Truncates prompt to a maximum word count"
  },
  {
    "id": "formatControl",
    "name": "Format Control",
    "level": "Level 2",
    "description": "Replaces verbose formatting instructions with symbols"
  }
]
```

---

### GET /api/generator/prompt

Generate a sample prompt for testing the optimizer.

**Query parameters:**

| Parameter | Values | Default |
|-----------|--------|---------|
| `type` | `CODING`, `EXPLAIN`, `DEBUG`, `WRITING`, `COMPARE` | `CODING` |
| `verbosity` | `LOW`, `MEDIUM`, `HIGH` | `HIGH` |
| `source` | `template`, `ai` | `template` |

**Example:** `GET /api/generator/prompt?type=DEBUG&verbosity=HIGH&source=template`

**Response:**

```json
{
  "prompt": "Hello there! I hope you're doing absolutely wonderfully today! I was truly hoping that you might be able to help me with something that has been giving me quite a bit of trouble...",
  "taskType": "DEBUG",
  "verbosity": "HIGH",
  "source": "template"
}
```

---

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Language | Java 21 |
| Framework | Spring Boot 3.5.16 |
| Build | Maven |
| Frontend | HTML5, CSS3, JavaScript (no external libraries) |
| AI API | OpenAI gpt-4o-mini |
| Token counting | jtokkit 1.1.0 (OpenAI tiktoken Java port, `o200k_base` encoder) |

The frontend deliberately uses no third-party libraries. All UI components — cards, toggles, tier buttons, modals, the token bar chart — are implemented in vanilla JavaScript and CSS.

---

## Getting Started

### Prerequisites

- Java 21+
- Maven 3.8+ (or use the included `mvnw` wrapper)

### Clone

```bash
git clone <repository-url>
cd BetterPromptByAndyy2.0
```

### Configure (optional)

To enable AI prompt generation and Quality Check, set your OpenAI API key through the `OPENAI_API_KEY` environment variable. `src/main/resources/application.properties` keeps the key as an environment-backed placeholder:

```properties
openai.api.key=${OPENAI_API_KEY:}
openai.api.url=https://api.openai.com/v1/chat/completions
openai.model=gpt-4o-mini
```

This is optional. The optimizer pipeline and template generator work fully without an API key.

### Run

```bash
# Using Maven wrapper (recommended)
./mvnw spring-boot:run

# Or build and run the jar
./mvnw clean package
java -jar target/BetterPromptByAndyy2.0-*.jar
```

### Access

Open `http://localhost:8080` in your browser.

---

## Benchmark

v1.8.0 introduces an offline benchmark harness that treats the optimizer as a black box and measures its effectiveness on a fixed dataset.

### Harness

- Implemented as a `@SpringBootTest`-based test tagged `@Tag("benchmark")`, located under `src/test/java/.../benchmark/`
- Autowires the production `RuleEngine` — no rule, engine, optimizer, or model class is modified
- Reads prompts from `benchmark/dataset/prompts.json`, runs each one through `RuleEngine.optimize(...)`, and writes two artefacts to `benchmark/results/`:
  - `benchmark-results.json` — machine-readable, structured as `overall` / `byRule` / `perPrompt`
  - `benchmark-report.md` — human-readable summary of the same run
- The `benchmark/results/` directory is gitignored. A static copy at `src/main/resources/static/benchmark-results.json` is committed explicitly so Page 5 has data to render.

### Findings (v1.8.0)

Two datasets were run through the harness:

| Dataset | Samples | Avg compression rate | Total tokens saved | Rules triggered |
|---------|---------|----------------------|--------------------|-----------------|
| Synthetic English stress prompts | 4 | 22.1% | 28 | 5 / 15 |
| Real-world Chinese prompts | 16 | 0.0% | 0 | 0 / 15 |

The Chinese dataset produced a `triggeredCount = 0` for every one of the 15 rules. The cause is that the rule library is English-centric:

- Filler, semantic compression, format control, constraint, and conflict pattern tables are all English word lists
- Sentence splitting uses ASCII `.?!` while real Chinese text uses the full-width forms `。？！`
- `DuplicatePhraseReducerRule`, `LengthControlRule`, and other rules tokenize with `split("\\s+")`, which does not split Chinese text (Chinese has no space-delimited word boundaries)

**Conclusion.** The optimizer is effective on the English inputs it was designed for (~22% average compression), but is effectively a no-op on real Chinese inputs (0% compression, zero rule triggers). This is a coverage problem in the rule library, not a design problem in the engine — `RuleEngine`, `RuleConfig`, `TokenCounter`, and `ProtectedTextProcessor` all continue to work correctly.

### New direction

- BetterPrompt's scope is being officially extended from an "English prompt optimizer" to a "bilingual (Chinese + English) prompt optimizer"
- Multilingual support is being promoted from a low-priority roadmap item to the current top priority
- The implementation strategy is to add dedicated Chinese rule classes (for example `ChineseFillerRemovalRule`) alongside the existing English ones rather than modifying the current English rules — preserving each rule's single responsibility and the existing "add a rule by touching only `RuleRegistryConfig`" architectural constraint
- The first step is a Chinese-language Filler Removal rule (a "swap the word list" change with the lowest risk profile), using the benchmark to verify that it lifts the Chinese compression rate above 0%

### Update (v1.8.1)

The first bilingual step landed. `ChineseFillerRemovalRule` is now registered right after `FillerRemovalRule`; a language gate ensures pure-English input passes through untouched.

| Dataset | Samples | Avg compression rate | Notes |
|---------|---------|----------------------|-------|
| Real-world Chinese prompts (v1.8.0 baseline) | 16 | 0.0% | Every one of the 15 rules had `triggeredCount = 0` |
| Real-world Chinese prompts (v1.8.1 with `ChineseFillerRemovalRule`) | 16 | **3.6%** | Chinese Filler Removal triggered on 3/16, saved ~5 tokens per trigger, max single-prompt compression 32.1% |
| Synthetic English stress prompts (unchanged) | 4 | 22.1% | Retained as an English-side reference |

The gap between 3.6% (real Chinese) and 22.1% (English stress) is not a bug: real-world Chinese prompts are inherently more concise and use less social filler than the deliberately-verbose English stress samples, so the ceiling for Chinese optimization is naturally lower. Chinese rules should be evaluated on coverage (how many prompts they trigger on) and tokens-saved-when-triggered, not by chasing the English number.

Engineering lesson recorded in `DEVLOG.md` (decision log, 2026/7/8): adding a new rule requires a **three-point sync** — `RuleRegistryConfig` + the frontend `state.rules` + the benchmark `DefaultRuleConfigs`. The first benchmark run showed `triggeredCount = 0` for the new Chinese rule because only the first two had been updated; `RuleEngine` treats a rule missing from `DefaultRuleConfigs` as disabled and marks it `skipped`, so the benchmark numbers were misleading until all three were aligned.

### Update (v1.8.3) — language-grouped benchmarking

The benchmark was upgraded to group results by language and to keep real data and synthetic stress samples strictly separate.

- **Dataset.** The dataset now holds 16 real-world Chinese prompts (`source: real-zh`) plus 4 synthetic English stress samples (`source: stress-en`) — one chatty/filler-heavy, one all-uppercase, one duplicate-sentence, one duplicate-format-request. Grouping keys off the `source` language suffix (`real-zh → zh`, `stress-en → en`), leaving room for a future `real-en` real-English group to join `en`.
- **Harness.** `BenchmarkHarness` now aggregates per language group. `benchmark-results.json` is emitted as a `groups` array — each group carries its own `groupId` / `label` / `sampleCount` / `overall` / `byRule` / `perPrompt` (identical field shapes to the old flat structure) — with the all-samples aggregate kept separately in `totalOverall`, never mixed into the groups. `benchmark-report.md` prints one section per group plus a total section.
- **Page 5.** Renders one panel per group (summary cards + per-rule chart + collapsible table), as described in the Features section above.

**Methodology (the important part).** Real data and synthetic stress samples are reported separately, on purpose. The real group answers *"is the optimizer effective on real input?"*; the synthetic group only answers *"do the rules fire correctly?"* — it is a sanity check for rule triggering, not a performance claim. The two numbers are never combined, and the synthetic group is labelled as such in the UI so a high figure cannot masquerade as real-world effectiveness. Current grouped result: **real Chinese group 3.6%** (honest baseline) vs **synthetic English group 38.0%** (validation-only). Mixing the two would be circular reasoning — averaging inputs deliberately built to trigger rules into the same number as real prompts would "prove" effectiveness by construction.

Old non-grouped `benchmark-results.json` files still render on Page 5 as a single group, so the frontend degrades gracefully.

### Update (v1.9.1) — a measured zero, and how it was established

The `real-zh` group was extended from 16 to 20 samples (`real-zh-017`–`020`), each targeting one scenario the protection layer used to fail on: `「」` preservation, `“”` followed by full-width punctuation, `《》` book-title marks, and a full-width-space indent combined with a polite prefix.

| Group | Metric | v1.9.0 → v1.9.1 |
|-------|--------|-----------------|
| `stress-en` | Total tokens saved 27, Avg 38.0%, Median 38.2%, Max 55.6% | All four unchanged, digit for digit |
| `real-zh` | Total tokens saved | 15 → 25 |
| `real-zh` | Avg compression rate | 3.6% → 4.3% |
| All samples | Total tokens saved / Avg | 42 → 52 tokens, 10.5% → 9.9% (a mixed figure, recorded only — not to be interpreted) |

**Attribution experiment.** To establish where the `real-zh` gain came from, an A/B run was performed: the new dataset was kept, the 8 changed `src/main` files were `git stash`ed back to their previous versions, and `mvnw clean test` forced a full recompile before re-running the benchmark. The reports came out **byte-identical apart from the `Generated` timestamp** — same 25 total tokens saved, same 6/20 for Chinese Filler Removal.

**Conclusion: this version's code fixes contributed exactly 0 to the benchmark.** The 15 → 25 improvement comes entirely from polite prefixes carried by the 4 new samples, and has nothing to do with the code changes.

That zero says two things at once. It confirms the changes broke no existing behaviour (zero cost), and it confirms the current dataset cannot detect the defects this version fixed (zero gain) — across the 20 real Chinese samples, the Chinese-quote protection path and the full-width-terminator deduplication path each fire zero times.

Method note: the first attempt at this A/B omitted `clean`, so Maven reported *Nothing to compile* because build products from the new code were still sitting in `target/`. The two identical reports were a caching artefact and proved nothing; the conclusion only holds for the re-run with `clean`. Recorded here for whoever repeats this.

This outcome matches what v1.9.0's DEVLOG predicted in advance: the pattern word lists are still English-only, recall on pure-Chinese input is still 0, and a correctness patch was not expected to lift the Chinese compression rate.

---

## Roadmap

> **Two independent version schemes.** The `vX.Y.Z` numbers below are *documentation* versions tracking feature evolution under the `major.minor.patch` convention fixed in the 2026/5/1 decision log; git tags run on a separate, independently incrementing counter, so the two never line up — documentation **v1.9.1** corresponds to git tag **v1.1.7**. The tag history predates that convention (and includes a legacy `v3.0` tag from before it), and when the documentation numbering was unified on 2026/5/1 the existing tags were deliberately kept rather than rewritten: republished tags would break every existing reference for no functional gain. A tag number lower than the documentation version therefore does not mean the repository is behind.

- [x] v1.0.0–v1.2.0 — Spring Boot project scaffold, REST API skeleton, Level 1 & 2 rules, Prompt Generator, three-page SPA (tag: v1.0.4)
- [x] v1.3.0 — Quality Check feature (OpenAI-powered side-by-side comparison)
- [x] v1.4.0 — AI Generate (OpenAI-powered prompt generation)
- [x] v1.4.1–v1.4.2 — Punctuation Normalizer + Number Normalizer (tag: v3.0)
- [x] v1.4.3 — Merged FillerRemovalRule (Input Cleaner + Redundancy Suppressor)
- [x] v1.5.0 — Real BPE tokenizer via jtokkit (o200k_base, aligned with gpt-4o-mini); MOCK label cleanup; version-numbering alignment
- [x] v1.5.1 — SentenceBudgetRule (sentence-count limit before word-budget truncation)
- [x] v1.5.2 — DuplicateSentenceRemoverRule (remove fully duplicated sentences)
- [x] v1.5.3 — CaseNormalizerRule (conservative all-uppercase prompt normalization)
- [x] v1.5.4 — DuplicatePhraseReducerRule (remove consecutive duplicated short phrases)
- [x] v1.5.5 — Protected Text Safety Layer (shared `ProtectedTextProcessor`; high-risk Level 1 text rules skip fenced code blocks and inline code)
- [x] v1.5.6 — OutputFormatDeduplicatorRule (remove repeated output-format instructions before sentence/length budgets)
- [x] v1.5.7 — Pipeline Stability Cleanup (rule-level fault isolation, `RuleConfig.getBooleanParam`, FormatControl protected text support, Page 3 action cleanup)
- [x] v1.5.8 — ConstraintDeduplicatorRule (remove repeated output constraints before sentence/length budgets)
- [x] v1.5.9 — InstructionConflictDetectorRule (diagnose conflicting output instructions without rewriting the prompt)
- [x] v1.6.0 — Quoted Text Protection and Page 3 Token Analysis display simplification
- [x] v1.6.1 — Rule defaults and robustness patch: protected filler removal, hard truncation rules default-disabled, and safer Quality Check request/JSON handling
- [x] v1.6.2 — Core Stability Cleanup: TaskAnalyzer WRITING classification fix, `RuleConfig.getDoubleParam(...)`, RuleEngine status preservation, protected text API naming cleanup, and focused regression tests
- [x] v1.7.0 — OpenAI Client Refactor + Quality Check Stability: shared `OpenAiChatClient`, Jackson-based OpenAI request/response handling, and `temperature = 0.0` scoring
- [x] v1.8.0 — Offline benchmark harness (`@SpringBootTest` + `@Tag("benchmark")`) and read-only Page 5 "Benchmark"; zero-invasion (no rule/engine/optimizer/model change); benchmark also surfaced that the current rule library is English-centric (0.0% avg compression on real Chinese prompts) and promoted bilingual support to the top-priority direction
- [x] v1.8.1 — `ChineseFillerRemovalRule` (Level 1, first bilingual step): removes Chinese social filler in three cumulative tiers (LOW = independent self-deprecation / openers / closings, MID = sentence-initial polite prefixes, HIGH = polite-shell unwrapping); language-gated so pure-English input passes through untouched; shares `ProtectedTextProcessor`; benchmark on 16 real-world Chinese prompts lifted the Chinese-side average compression from 0.0% to 3.6%
- [x] v1.8.2 — UI visual redesign (pure CSS): unified design-system variables (single accent + grayscale + two semantic colours, 8px spacing, shared radius/shadow, four-tier type scale), global 1280px max-width fix, and Page 1 sticky sidebar; `style.css` only, no `index.html` / `app.js` / Java change
- [x] v1.8.3 — Language-grouped benchmarking: dataset extended with 4 synthetic English stress samples (`stress-en`) alongside the 16 real Chinese prompts (`real-zh`); `BenchmarkHarness` aggregates per language group into a `groups` structure (each with its own `overall` / `byRule` / `perPrompt`) plus a separate `totalOverall`; Page 5 renders one panel per group with a synthetic-sample warning, sortable/collapsible tables, and graceful fallback for old non-grouped JSON. Real vs synthetic numbers are reported separately (real Chinese 3.6% honest baseline, synthetic English 38.0% validation-only)
- [x] v1.8.4 — Repository credibility cleanup (no new user-facing feature): removed a stray `tatus` file accidentally committed via a mistyped `git status` redirect; added `* text=auto` to `.gitattributes` to eliminate cross-platform CRLF noise (a fresh clone on Linux/macOS previously showed 8 files / 6914 line changes with zero real content difference); upgraded Spring Boot 3.2.12 → 3.5.16 so `pom.xml` matches the 3.5 already documented in the badge and Tech Stack table (zero code change, all 83 tests passing); added `ChineseFillerRemovalRuleTest` (9 tests) covering the three cumulative tiers, the language gate, the `麻烦(?!你?了)` lookahead boundary, and the do-not-delete list — closing the project's only untested rule and taking the suite from 83 to 92 tests. No rule / engine / model / frontend change
- [x] v1.9.0 — Shared `SentenceSplitter` utility (`optimizer/util/`, a sibling of `ProtectedTextProcessor` — not a pipeline rule, not registered, no rule card): replaced five byte-identical copies of the inline regex `[^.!?]+[.!?]?` and widened the terminator set from ASCII `.!?` to `.!?。！？；`, so `DuplicateSentenceRemoverRule`, `ConstraintDeduplicatorRule`, `OutputFormatDeduplicatorRule`, `InstructionConflictDetectorRule`, and `SentenceBudgetRule` all gained Chinese sentence splitting in one change. Three of them went from a complete no-op on Chinese input to working; the conflict detector's verdicts are unchanged but its evidence narrowed from the whole paragraph to the exact matching sentence (detect-only contract explicitly asserted); Sentence Budget additionally collapsed a second ASCII-only terminator check so Chinese and English ellipsis output no longer diverge. Two conservation regressions were found and fixed along the way — full-width terminators being silently dropped (fixed by the invariant `String.join("", split(text)).equals(text)`) and `U+3000` being duplicated (fixed by making `isBoundaryWhitespace` the single whitespace definition, plus two written `splitTrimmed` contracts); both fixes were mutation-verified by temporarily restoring the old implementation to confirm the tests actually go red. Added `SentenceSplitterTest` (20) and `SentenceBudgetRuleTest` (11, closing another zero-coverage rule), taking the suite from 92 to 123 tests. No engine / model / config / frontend change; pattern word lists deliberately untouched
- [x] v1.9.1 — Correctness-only release fixing three cases of "an ASCII-only definition leaking into the Chinese path". (1) `ProtectedTextProcessor`'s quote delimiters are now classified by whether the opening and closing marks differ, not by language: class A (`「」` `『』` `《》` `“”`) skips the boundary check entirely, class B (`"` `'`) keeps the heuristic with its allow-list widened to CJK ideographs, CJK punctuation, and full-width characters; `‘’` stays in class B because `’` doubles as an English apostrophe. Before this, `「」` `『』` `《》` were not recognized at all, and `“”` failed whenever the closer was followed by full-width punctuation or a Chinese character — the layer only worked when a closer was followed by ASCII punctuation or ended the string. (2) Class A pairs by nearest match rather than first match, so one mistyped opening mark cannot silently mark the rest of the prompt as protected and immune to every rule. (3) `SentenceSplitter` exports `WHITESPACE` (`\p{javaWhitespace}`, the same definition as `isBoundaryWhitespace`) and `TERMINATOR_CLASS`, wired into the five language-neutral normalization points plus every regex in `ChineseFillerRemovalRule`, extending v1.9.0's single-definition principle from the predicate layer to the regex layer; three `split("\\s+")` sites were deliberately left alone as they need a word segmenter. 12 tests added (10 of them red when written, green after the implementation), taking the suite from 123 to 135. Benchmark impact was **measured at exactly zero** via a `git stash` + `mvnw clean test` A/B run — the `real-zh` gain of 15 → 25 tokens comes entirely from the 4 new dataset samples, not from the code. Also folded in `SentenceBudgetRuleTest.java`, which was left untracked when v1.9.0 was committed and therefore absent from tag v1.1.6

Future upgrade candidates:

| Area | Direction |
|------|-----------|
| Structured Prompt Compressor | Future advanced rule for structured prompts / prompt templates; may compress obvious section headings and template scaffolding after further evaluation |
| Local rule corpus expansion | Broaden offline pattern coverage without adding LLM API calls |
| Externalized pattern libraries | Move selected Java pattern lists toward JSON/YAML configs such as `filler_patterns.json`, `semantic_compression_pairs.json`, `constraint_patterns.json`, `conflict_patterns.json`, and `format_patterns.json` |
| Larger local datasets | Expand filler phrases, polite openers, closing remarks, verbose-to-concise pairs, constraint expressions, conflict patterns, and format instruction patterns |
| Conflict handling | Add severity scoring and suggestion-only conflict resolution |
| Sentence budget | Add protected-aware and importance-aware sentence selection |
| Length control | Replace hard truncation with importance-aware trimming |
| Protected text | Expand protection to JSON-like blocks, Markdown tables, and optional custom delimiters |
| Quality Check refinement | Improve evaluation granularity while keeping the response shape stable |
| Visual diff redesign | Optional future quote-aware visual diff for final result comparison |
| Semantic coverage | Explore semantic-similarity based compression and deduplication |
| Multilingual support (top priority; v1.8.1, v1.9.0, and v1.9.1 landed) | `ChineseFillerRemovalRule` is live (Chinese benchmark 0.0% → 3.6%); v1.9.0's shared `SentenceSplitter` extended `.?!` to `.!?。！？；` so `DuplicateSentenceRemoverRule` / `ConstraintDeduplicatorRule` / `OutputFormatDeduplicatorRule` / `InstructionConflictDetectorRule` / `SentenceBudgetRule` all split Chinese correctly; v1.9.1 closed three ASCII-only definition leaks (CJK quote protection, nearest-match pairing, regex-layer whitespace/terminator constants) at a measured benchmark contribution of exactly 0. Next up — and still the single largest gap: the rules' `FORMAT_PATTERNS` / `CONSTRAINT_PATTERNS` / `INSTRUCTION_PATTERNS` are English-only, so recall on pure-Chinese input is still 0. Then a Chinese-side Semantic Compressor and a Chinese benchmark sample set that can actually exercise the quote-protection and full-width-terminator paths (currently 0 hits across 20 samples) |

---

## Engineering Decisions

### Why Strategy + Chain of Responsibility instead of a monolithic optimizer?

A single class that applies all transformations in one pass would be simpler to write initially — but it makes testing, debugging, and extension significantly harder. With the Strategy pattern, each rule is independently testable and has a single reason to change. With the Chain of Responsibility, the pipeline is auditable: you can see exactly which rule made which change and how many tokens it saved. When a user reports unexpected output, the step-by-step log makes the cause immediately visible.

The practical payoff: when adding a new rule, only one file changes (`RuleRegistryConfig`). No existing code is touched, so no existing behavior can break.

### Why keyword matching for task classification instead of ML?

A machine learning classifier for five task categories would require a labeled training set, model hosting, inference latency, and retraining infrastructure. For this project, the classification is recorded in the rule's step changes for visibility/debugging; it does not need to be perfect, it needs to be fast and transparent.

Keyword matching is deterministic, zero-latency, fully debuggable, and requires no external dependencies. If the classification is wrong, the cause is immediately visible in the keyword list. An ML model would require explainability tooling to achieve the same level of transparency.

v1.6.2 tightened the keyword priority so writing prompts are not accidentally caught by coding keywords. In particular, broad `write` matching no longer causes `Write an email...` to classify as CODING; it is treated as WRITING. This is still deterministic keyword matching, not an ML classifier.

### Why jtokkit BPE for token counting?

The optimizer's core value proposition is "reduce token usage" — which
demands that token counts match what the LLM actually sees. Whitespace-split
word count was the v1.0.0 placeholder, and it was systematically wrong:
punctuation was undercounted (`Hello world!` reports 2 words but 3 BPE tokens),
sub-word splits were invisible, and the resulting compression ratios drifted
from reality the longer the prompt got. v1.5.0 replaces this with
[jtokkit](https://github.com/knuddels/jtokkit), a Java port of OpenAI's
tiktoken, using the `o200k_base` encoder — the same vocabulary used by
`gpt-4o-mini`, which this project already calls for AI Generate and Quality Check.

The architecture made this swap clean: every token count in the codebase goes
through `TokenCounter.count(String)`, so the BPE upgrade was a single-file
change with zero modifications to the 11 call sites. Rules that needed
"word count" semantics (TaskAnalyzer's complexity thresholds, LengthControl's
`maxWords` budget) were migrated to a new `TokenCounter.wordCount()` method —
keeping logical decisions on word count while showing real BPE numbers
in the UI.

### Why a ProtectedTextProcessor utility instead of a visible rule?

v1.5.5 protects Markdown fenced code blocks and inline code inside the high-risk Level 1 transformation rules themselves. v1.6.0 extends the same shared safety layer to quoted text. This is implemented as `ProtectedTextProcessor`, not as a separate frontend rule card or normal pipeline rule. v1.6.2 adds the clearer public API `transformOutsideProtectedText(...)`; the old `transformOutsideMarkdownCode(...)` remains as a backward-compatible wrapper.

The current scope is deliberately partial: fenced code blocks, inline code, and quoted text are preserved byte-for-byte, while normal text outside those regions can still be optimized. v1.5.7 extends this protection to `FormatControlRule`, v1.5.8 extends it to `ConstraintDeduplicatorRule`, and v1.5.9 extends it to `InstructionConflictDetectorRule` as well as the high-risk Level 1 text rules. `FillerRemovalRule` now uses the same protected text layer for social-filler cleanup. Markdown tables, JSON-like blocks outside fenced code, and custom delimiters remain future work.

Quoted text protection covers straight double quotes, straight single quotes, curly double quotes, curly single quotes, and (since v1.9.1) the CJK quotation marks `「」`, `『』`, and `《》`. It is meant to preserve user-provided examples, source sentences, and quoted phrases such as `"in order to make a decision"` while still allowing surrounding natural-language text to be optimized.

### Why classify quote delimiters by ambiguity instead of by language?

The opening/closing decision ran through `isValidOpeningQuote` / `isValidClosingQuote`, whose boundary allow-lists were entirely ASCII punctuation. The implicit assumption — *next to a quote there is either whitespace or English punctuation* — is a fact about English typography. Chinese does not delimit words with spaces, so quotes sit flush against ideographs and full-width punctuation, and the layer failed on essentially all Chinese text.

The obvious fix is a Chinese branch. The better fix is noticing that the real distinction is not linguistic. For `「」`, `『』`, `《》`, and `“”` the opening and closing marks are *different characters*: seeing one already tells you which end it is, so a boundary heuristic carries no information and can only reject valid pairs. For `"` and `'` the two ends are the *same character*, and without context there is no way to tell them apart — the heuristic is genuinely load-bearing there. Splitting on ambiguity rather than language keeps the logic at two cases instead of growing one branch per language, each needing its own hand-built allow-list.

`‘’` is the exception that proves the classification is about ambiguity: the marks differ, but `’` also serves as the English apostrophe, so class A would close the quote in `I said ‘it isn't so’` at `isn'`. It stays in class B.

### Why nearest-match pairing for unambiguous quotes?

First-match pairing means one mistyped opening mark can pair with a closer far downstream, and everything in between is treated as protected — a single typo silently makes the rest of the prompt immune to every optimization rule, with nothing in the output to indicate it happened. Nearest-match pairing (resetting the start position when the same opening mark reappears) fails in the opposite direction: it may protect too little, which is visible in the result. Protecting less is recoverable; protecting more, silently, is not.

### Why `\p{javaWhitespace}` instead of `[\s　]`?

`\p{javaWhitespace}` maps directly onto `Character.isWhitespace`, which is exactly what the `isBoundaryWhitespace` predicate is built on — the regex constant and the predicate are two spellings of one definition, not two definitions that happen to agree. `[\s　]` would patch the one gap already known to hurt while leaving the regex layer and the predicate layer as independent definitions, free to drift apart again. v1.9.0 established a single definition at the predicate layer; v1.9.1 extended that to the regex layer rather than adding a second correct-looking spelling.

### Why extract a shared SentenceSplitter instead of editing five rules?

Five rule classes each carried a byte-identical copy of `Pattern.compile("[^.!?]+[.!?]?")` and the same `find / trim / skip-blank` loop. Editing them in place would mean writing the terminator set five times, re-editing five files every time it changes, and accepting that the five copies can silently drift apart — the hardest class of bug to find, because nothing looks wrong at any single call site. Extracting `SentenceSplitter` made widening the terminator set a single-point change that five rules inherited at once.

It follows the precedent set by `ProtectedTextProcessor` (v1.5.5): a capability that many rules depend on but that is not itself a step in the pipeline belongs in the utility layer, not in `RuleRegistryConfig` and not on a rule card. The payoff showed up immediately — exporting `isTerminator(char)` is what exposed a *second*, unrelated ASCII-only terminator check hiding inside `SentenceBudgetRule`'s ellipsis logic, which had drifted out of sync with that class's own sentence splitting.

### Why re-derive a legacy behaviour instead of carrying it forward?

The old splitting regex required every sentence to contain at least one non-terminator character, so a stray terminator was silently dropped. In English this was nearly harmless — consecutive `!!` is rare — and it survived a dozen releases without incident. The instinct was therefore to treat it as an existing quirk and port it over. That was wrong in two ways.

First, the behaviour's harmlessness was a property of the *input range*, not of the code. Once the terminator set covers Chinese, `？！` is a common pairing, and the same rule stops being a quirk and starts being data loss. Widening what a component is used for invalidates every implicit precondition it was relying on.

Second, the attribution was wrong. Testing the old regex showed it did not recognize full-width terminators at all, so `？！` fell into `[^.!?]+` and was preserved — the old code did not lose those characters. The loss was introduced by this change. Misattributing a new regression as inherited technical debt is how it ends up deprioritized. The general lesson: when something feels like a pre-existing problem, run the old implementation as a control before classifying it.

Both fixes were then expressed as machine-checkable invariants rather than case-by-case review — `String.join("", split(text)).equals(text)` for loss, and the `splitTrimmed` no-residue contract for duplication — and each was mutation-verified by temporarily restoring the old implementation to confirm the tests actually fail.

### Why does Page 3 show plain text instead of inline diff?

Page 3 is the final Token Analysis summary, not the detailed audit trail. Earlier inline red/green diff highlighting could make quoted text, repeated phrases, punctuation adjacency, and partial phrase replacements look more changed than they really were. The final Original Prompt / Optimized Prompt comparison therefore uses plain text side by side. Page 2 remains the place to inspect rule-level before/after cards, change logs, and token deltas.

### Why keep core optimization offline and rule-based?

BetterPrompt's core value is reducing token usage, so the optimizer avoids extra LLM API calls for routine cleanup whenever deterministic rules can do the job. Filler removal, semantic compression, constraint deduplication, conflict detection, and format normalization are intentionally built from local patterns and phrase pairs first.

Future coverage should come primarily from local rule corpus expansion: larger pattern libraries for filler phrases, polite openers, closing remarks, verbose-to-concise phrase pairs, constraint expressions, conflict patterns, and format instruction patterns. This keeps optimization low-cost, explainable, easy to unit test, and easy to review in version control.

### Why add constraint deduplication as a separate Level 2 rule?

Output constraints such as "be concise", "give examples", and "explain step by step" control the model's response style rather than the user's task content. v1.5.8 handles repeated constraints with deterministic sentence-level pattern matching, keeping the first occurrence of each constraint type and deleting later duplicates. This keeps the behavior auditable and avoids LLM-based judgment while leaving output-format deduplication and future conflict resolution as separate responsibilities.

### Why is conflict detection diagnosis-only?

v1.5.9 deliberately detects conflicts without editing the prompt because automatic conflict resolution can easily change user intent. `InstructionConflictDetectorRule` reports pairs such as `CONCISE` vs `DETAILED`, `ONE_SENTENCE` vs `STEP_BY_STEP`, and `JSON` vs `MARKDOWN` in the step changes, but keeps `outputText` unchanged and records `tokensSaved = 0`.

Future versions may add severity scores and suggestion-only resolution. The detector should continue to avoid direct prompt rewrites unless the user explicitly chooses a resolution, because automatic edits can alter intent.

### Why isolate individual rule failures?

v1.5.7 makes `RuleEngine` fault-tolerant at the rule level. A single failed rule now produces a `status="error"` step, leaves `currentText` unchanged, and lets later rules continue. This keeps one narrow regression from taking down the whole optimization pipeline and preserves the per-step audit trail for debugging.

Boolean and double rule parameters are centralized through `RuleConfig.getBooleanParam(String key, boolean defaultValue)` and `RuleConfig.getDoubleParam(String key, double defaultValue)`, so rules such as `DuplicateSentenceRemoverRule`, `DuplicatePhraseReducerRule`, and `CaseNormalizerRule` share consistent parameter-reading paths.

### Why LOW / MID / HIGH instead of exposing raw numeric parameters?

Exposing raw numbers to a UI creates a usability problem: a user setting `aggressiveness=47` has no intuition for what that means. Mapping slider values to named tiers (LOW / MID / HIGH) gives each level a clear, documented meaning — users can predict the effect before running the pipeline. The underlying parameter is still a numeric range (0–100) passed through the API, so programmatic callers retain full control. The tier names are a presentation layer, not a constraint on the data model.

---

*Built by Andy*
