package com.betterprompt.betterpromptbyandyy2.api;

import com.betterprompt.betterpromptbyandyy2.model.QualityComparisonResult;
import com.betterprompt.betterpromptbyandyy2.service.OpenAiChatClient;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class QualityComparisonControllerTest {

    @Test
    void missingTokensBeforeReturnsBadRequest() {
        OpenAiChatClient openAiChatClient = mock(OpenAiChatClient.class);
        QualityComparisonController controller = new QualityComparisonController(openAiChatClient);

        ResponseEntity<?> response = controller.compare(Map.of(
                "originalPrompt", "Explain arrays.",
                "optimizedPrompt", "Explain arrays briefly.",
                "tokensAfter", 4
        ));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatusCode.valueOf(400));
        assertThat(response.getBody()).isInstanceOfSatisfying(Map.class, body ->
                assertThat(body).containsEntry("error", "tokensBefore must be a number greater than 0"));
        verifyNoInteractions(openAiChatClient);
    }

    @Test
    void openAiApiKeyErrorStillReturns500ErrorBody() throws Exception {
        OpenAiChatClient openAiChatClient = mock(OpenAiChatClient.class);
        when(openAiChatClient.chat(anyString(), anyString(), eq(0.7)))
                .thenThrow(new IllegalStateException("OPENAI_API_KEY is not configured"));
        QualityComparisonController controller = new QualityComparisonController(openAiChatClient);

        ResponseEntity<?> response = controller.compare(Map.of(
                "originalPrompt", "Explain arrays.",
                "optimizedPrompt", "Explain arrays briefly.",
                "tokensBefore", 10,
                "tokensAfter", 8
        ));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatusCode.valueOf(500));
        assertThat(response.getBody()).isInstanceOfSatisfying(Map.class, body ->
                assertThat(body).containsEntry("error", "OPENAI_API_KEY is not configured"));
    }

    @Test
    void compareUsesClientAndStableScoringTemperature() throws Exception {
        OpenAiChatClient openAiChatClient = mock(OpenAiChatClient.class);
        when(openAiChatClient.chat(anyString(), eq("Explain arrays."), eq(0.7)))
                .thenReturn("Original answer");
        when(openAiChatClient.chat(anyString(), eq("Explain arrays briefly."), eq(0.7)))
                .thenReturn("Optimized answer");
        when(openAiChatClient.chat(anyString(), contains("原始Prompt: Explain arrays."), eq(0.0)))
                .thenReturn("""
                        {
                          "relevanceBefore": 6,
                          "relevanceAfter": 8,
                          "densityBefore": 5,
                          "densityAfter": 8,
                          "clarityBefore": 6,
                          "clarityAfter": 9,
                          "naturalSummary": "优化后更清晰。"
                        }
                        """);
        QualityComparisonController controller = new QualityComparisonController(openAiChatClient);

        ResponseEntity<?> response = controller.compare(Map.of(
                "originalPrompt", "Explain arrays.",
                "optimizedPrompt", "Explain arrays briefly.",
                "tokensBefore", 10,
                "tokensAfter", 8
        ));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatusCode.valueOf(200));
        assertThat(response.getBody()).isInstanceOfSatisfying(QualityComparisonResult.class, result -> {
            assertThat(result.getOriginalAnswer()).isEqualTo("Original answer");
            assertThat(result.getOptimizedAnswer()).isEqualTo("Optimized answer");
            assertThat(result.getOriginalScore()).isEqualTo(6);
            assertThat(result.getOptimizedScore()).isEqualTo(8);
        });
        verify(openAiChatClient).chat(anyString(), eq("Explain arrays."), eq(0.7));
        verify(openAiChatClient).chat(anyString(), eq("Explain arrays briefly."), eq(0.7));
        verify(openAiChatClient).chat(anyString(), contains("原始Prompt: Explain arrays."), eq(0.0));
    }
}
