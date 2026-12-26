<p align="right"><a href="status.zh.md"><img src="assets/lang-en.svg" alt="English · 切换到中文" height="34"></a></p>

<sub>[🏠 BetterPrompt](../README.md) › [📘 Docs](README.md) › Status and plans</sub>

# 🚦 Status and plans

<img src="assets/progress.en.svg" alt="Road with seven milestones: five done, Chinese prompts in progress, longer chats not started" width="100%">

Current version: **1.9.1** (August 2026).

## ✅ Works today

- [x] 16 rules, 14 on by default
- [x] Web page with five views
- [x] Real token counts, with the same word list as `gpt-4o-mini`
- [x] Quotes, Chinese quotation marks and code are protected
- [x] One failing rule does not stop the others
- [x] An offline test with 24 sample prompts
- [x] 135 automatic tests

## 🔨 In progress: Chinese prompts

- [x] Remove Chinese greetings and thanks
- [x] Recognise where Chinese sentences end
- [x] Recognise Chinese quotation marks
- [ ] Recognise Chinese requests such as "keep it short" (**the biggest gap**)
- [ ] Shorten wordy Chinese phrases
- [ ] Collect test questions that contain quotes and repeated sentences

## ⏳ Ideas for later

- [ ] Handle a whole conversation, not just one prompt
- [ ] Suggest how to solve a conflict between two requests
- [ ] Cut long prompts by importance instead of cutting the end
- [ ] Protect tables and JSON data as well

## ⚠️ Known limits

| Limit | Effect |
| --- | --- |
| Quotes inside quotes | Only the inner pair is protected: `「外「内」外」` |
| Chinese sentences are joined with a space | An extra space can appear between them |
| The test set never triggers Chinese quote protection | That feature is covered by automatic tests only |
| Quality Check is graded by the AI that wrote the answers | Treat the score as a hint |

<sub>About version numbers: the documents count 1.9.1, the git tags count separately (v1.1.7). Both are kept so that old links stay valid.</sub>
