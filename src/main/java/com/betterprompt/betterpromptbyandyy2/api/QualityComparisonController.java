package com.betterprompt.betterpromptbyandyy2.api;

import com.betterprompt.betterpromptbyandyy2.model.QualityComparisonResult;
import com.betterprompt.betterpromptbyandyy2.service.OpenAiChatClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * POST /api/compare
 *
 * Accepts { originalPrompt, optimizedPrompt, tokensBefore, tokensAfter },
 * calls gpt-4o-mini to generate answers and score them, then returns
 * a QualityComparisonResult with scores, verdict, and optimizationScore.
 *
 * OpenAI HTTP details are delegated to OpenAiChatClient.
 */
@RestController
@RequestMapping("/api")
public class QualityComparisonController {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final OpenAiChatClient openAiChatClient;

    public QualityComparisonController(OpenAiChatClient openAiChatClient) {
        this.openAiChatClient = openAiChatClient;
    }

    @PostMapping("/compare")
    public ResponseEntity<?> compare(@RequestBody Map<String, Object> body) {
        CompareRequest request = validateRequest(body);
        if (request.error() != null) {
            return ResponseEntity.badRequest().body(Map.of("error", request.error()));
        }

        try {
            String originalPrompt  = request.originalPrompt();
            String optimizedPrompt = request.optimizedPrompt();
            int tokensBefore = request.tokensBefore();
            int tokensAfter  = request.tokensAfter();

            // ── Step 1: parallel answer generation ────────────────────────
            String answerSystem =
                "你是一个直接回答问题的助手。用自然流畅的语言回答，\n" +
                "不要使用任何 markdown 格式，不要用代码块、标题、编号、\n" +
                "加粗等符号。像和人对话一样，直接说清楚答案。";

            CompletableFuture<String> origFuture = CompletableFuture.supplyAsync(() -> {
                try { return openAiChatClient.chat(answerSystem, originalPrompt, 0.7); }
                catch (Exception e) { throw new RuntimeException(e); }
            });
            CompletableFuture<String> optFuture = CompletableFuture.supplyAsync(() -> {
                try { return openAiChatClient.chat(answerSystem, optimizedPrompt, 0.7); }
                catch (Exception e) { throw new RuntimeException(e); }
            });

            String originalAnswer  = origFuture.get();
            String optimizedAnswer = optFuture.get();

            // ── Step 2: quality scoring (six dimensions + natural summary) ──
            String system =
                "你是一个严格的 prompt 回答质量评估员，只返回 JSON，不输出任何其他内容。";

            String userMsg =
                "你是一个严格的 prompt 回答质量评估员。评分标准：\n" +
                "- 5分 = 合格，能回答问题但有明显不足\n" +
                "- 7分 = 良好，回答准确且基本完整\n" +
                "- 9分以上 = 优秀，必须有充分理由才能给\n" +
                "- 不要因为回答\"看起来很长很详细\"就给高分\n\n" +
                "请从三个维度分别评估原始回答和优化后回答：\n" +
                "1. 切题性（Relevance）：回答是否直接回应了问题核心\n" +
                "2. 信息密度（Density）：有效信息量与总字数的比值，冗余多则扣分\n" +
                "3. 表达清晰度（Clarity）：逻辑是否清晰，是否容易理解\n\n" +
                "原始Prompt: " + originalPrompt + "\n原始回答: " + originalAnswer + "\n\n" +
                "优化后Prompt: " + optimizedPrompt + "\n优化后回答: " + optimizedAnswer + "\n\n" +
                "同时写一段详细的自然语言分析（5-8句话，中文），内容必须包含：\n" +
                "第一，把原始 prompt 和优化后 prompt 的完整内容各用一句话复述一遍\n" +
                "第二，分别说明切题性、信息密度、表达清晰度三个维度，\n" +
                "      原始回答和优化后回答各自表现如何，要举出具体例子\n" +
                "第三，最后说明这次优化整体是否值得，理由是什么\n" +
                "不要用\"总的来说\"、\"综上所述\"这类开头，\n" +
                "不要用任何 markdown 格式，纯自然语言段落\n\n" +
                "严格按此 JSON 格式返回，不要有任何其他文字：\n" +
                "{\n" +
                "  \"relevanceBefore\": 数字,\n" +
                "  \"relevanceAfter\": 数字,\n" +
                "  \"densityBefore\": 数字,\n" +
                "  \"densityAfter\": 数字,\n" +
                "  \"clarityBefore\": 数字,\n" +
                "  \"clarityAfter\": 数字,\n" +
                "  \"naturalSummary\": \"中文总结\"\n" +
                "}";

            String scoreContent    = openAiChatClient.chat(system, userMsg, 0.0);
            String scoreJson       = extractJsonObject(scoreContent);
            JsonNode scoreRoot      = objectMapper.readTree(scoreJson);

            int relevanceBefore = readScore(scoreRoot, "relevanceBefore", 5);
            int relevanceAfter  = readScore(scoreRoot, "relevanceAfter", 5);
            int densityBefore   = readScore(scoreRoot, "densityBefore", 5);
            int densityAfter    = readScore(scoreRoot, "densityAfter", 5);
            int clarityBefore   = readScore(scoreRoot, "clarityBefore", 5);
            int clarityAfter    = readScore(scoreRoot, "clarityAfter", 5);
            String naturalSummary = scoreRoot.path("naturalSummary").asText("");

            int originalScore  = (int) Math.round((relevanceBefore + densityBefore + clarityBefore) / 3.0);
            int optimizedScore = (int) Math.round((relevanceAfter  + densityAfter  + clarityAfter)  / 3.0);

            // ── Step 3: token efficiency gain (%) ─────────────────────────
            // efficiencyBefore = originalScore  / tokensBefore
            // efficiencyAfter  = optimizedScore / tokensAfter
            // optimizationScore = (efficiencyAfter - efficiencyBefore) / efficiencyBefore × 100
            double efficiencyBefore = tokensBefore > 0 ? (double) originalScore  / tokensBefore : 0;
            double efficiencyAfter  = tokensAfter  > 0 ? (double) optimizedScore / tokensAfter  : 0;

            double optimizationScore;
            if (efficiencyBefore > 0) {
                optimizationScore = Math.round(
                        ((efficiencyAfter - efficiencyBefore) / efficiencyBefore) * 10000.0
                ) / 100.0;
            } else {
                optimizationScore = 0.0;
            }

            String verdict;
            if      (optimizationScore >= 20) verdict = "显著提升";
            else if (optimizationScore >=  5) verdict = "轻微提升";
            else if (optimizationScore >= -5) verdict = "无明显变化";
            else                              verdict = "优化后变差";

            QualityComparisonResult result = new QualityComparisonResult();
            result.setOriginalPrompt(originalPrompt);
            result.setOptimizedPrompt(optimizedPrompt);
            result.setOriginalAnswer(originalAnswer);
            result.setOptimizedAnswer(optimizedAnswer);
            result.setOriginalScore(originalScore);
            result.setOptimizedScore(optimizedScore);
            result.setRelevanceScoreBefore(relevanceBefore);
            result.setRelevanceScoreAfter(relevanceAfter);
            result.setDensityScoreBefore(densityBefore);
            result.setDensityScoreAfter(densityAfter);
            result.setClarityScoreBefore(clarityBefore);
            result.setClarityScoreAfter(clarityAfter);
            result.setNaturalSummary(naturalSummary);
            result.setTokensBefore(tokensBefore);
            result.setTokensAfter(tokensAfter);
            result.setOptimizationScore(optimizationScore);
            result.setVerdict(verdict);

            return ResponseEntity.ok(result);

        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", rootMessage(e)));
        }
    }

    // ── Request validation ──────────────────────────────────────────────────

    private CompareRequest validateRequest(Map<String, Object> body) {
        if (body == null) {
            return CompareRequest.error("Request body is required");
        }

        Object originalPrompt = body.get("originalPrompt");
        if (!(originalPrompt instanceof String original) || original.isBlank()) {
            return CompareRequest.error("originalPrompt must be a non-blank string");
        }

        Object optimizedPrompt = body.get("optimizedPrompt");
        if (!(optimizedPrompt instanceof String optimized) || optimized.isBlank()) {
            return CompareRequest.error("optimizedPrompt must be a non-blank string");
        }

        Object tokensBefore = body.get("tokensBefore");
        if (!(tokensBefore instanceof Number before) || before.intValue() <= 0) {
            return CompareRequest.error("tokensBefore must be a number greater than 0");
        }

        Object tokensAfter = body.get("tokensAfter");
        if (!(tokensAfter instanceof Number after) || after.intValue() <= 0) {
            return CompareRequest.error("tokensAfter must be a number greater than 0");
        }

        return new CompareRequest(original, optimized, before.intValue(), after.intValue(), null);
    }

    private int readScore(JsonNode root, String field, int defaultValue) {
        JsonNode node = root.path(field);
        if (node.isNumber()) {
            return clampScore((int) Math.round(node.asDouble()));
        }
        if (node.isTextual()) {
            try {
                return clampScore((int) Math.round(Double.parseDouble(node.asText().trim())));
            } catch (Exception ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private int clampScore(int score) {
        return Math.max(1, Math.min(10, score));
    }

    private record CompareRequest(
            String originalPrompt,
            String optimizedPrompt,
            int tokensBefore,
            int tokensAfter,
            String error
    ) {
        private static CompareRequest error(String error) {
            return new CompareRequest(null, null, 0, 0, error);
        }
    }

    // ── Response parsing ─────────────────────────────────────────────────────

    /**
     * Strips markdown code fences if present, then finds the outermost { … } object.
     * Handles responses like ```json\n{...}\n```.
     */
    private String extractJsonObject(String content) {
        // Strip markdown fences
        if (content.contains("```")) {
            int fence = content.indexOf("```");
            int nl    = content.indexOf('\n', fence);
            int end   = content.indexOf("```", nl + 1);
            if (nl >= 0 && end > nl) {
                content = content.substring(nl + 1, end).trim();
            }
        }
        int start = content.indexOf('{');
        int end   = content.lastIndexOf('}');
        return (start >= 0 && end > start) ? content.substring(start, end + 1) : content;
    }

    private String rootMessage(Throwable throwable) {
        Throwable root = throwable;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        String message = root.getMessage();
        return message != null && !message.isBlank()
                ? message
                : root.getClass().getSimpleName();
    }
}
