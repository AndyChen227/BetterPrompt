package com.betterprompt.betterpromptbyandyy2.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Unified client for OpenAI Chat Completions.
 * Handles API key validation, request JSON construction,
 * HTTP calls, and response JSON parsing.
 */
@Service
public class OpenAiChatClient {

    private final String openaiApiKey;
    private final String openaiApiUrl;
    private final String openaiModel;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired
    public OpenAiChatClient(
            @Value("${openai.api.key}") String openaiApiKey,
            @Value("${openai.api.url}") String openaiApiUrl,
            @Value("${openai.model}") String openaiModel,
            ObjectMapper objectMapper
    ) {
        this(openaiApiKey, openaiApiUrl, openaiModel, objectMapper, HttpClient.newHttpClient());
    }

    OpenAiChatClient(
            String openaiApiKey,
            String openaiApiUrl,
            String openaiModel,
            ObjectMapper objectMapper,
            HttpClient httpClient
    ) {
        this.openaiApiKey = openaiApiKey;
        this.openaiApiUrl = openaiApiUrl;
        this.openaiModel = openaiModel;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    public String chat(String systemPrompt, String userPrompt) throws Exception {
        return chat(systemPrompt, userPrompt, 0.7);
    }

    public String chat(String systemPrompt, String userPrompt, double temperature) throws Exception {
        if (!isApiKeyConfigured()) {
            throw new IllegalStateException("OPENAI_API_KEY is not configured");
        }
        if (userPrompt == null || userPrompt.isBlank()) {
            throw new IllegalArgumentException("userPrompt must be a non-blank string");
        }

        String requestBody = objectMapper.writeValueAsString(buildRequestBody(systemPrompt, userPrompt, temperature));
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(openaiApiUrl))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + openaiApiKey)
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new RuntimeException("OpenAI returned " + response.statusCode() + ": " + response.body());
        }

        return extractContent(response.body());
    }

    private Map<String, Object> buildRequestBody(String systemPrompt, String userPrompt, double temperature) {
        List<Map<String, String>> messages = new ArrayList<>();
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            messages.add(Map.of("role", "system", "content", systemPrompt));
        }
        messages.add(Map.of("role", "user", "content", userPrompt));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", openaiModel);
        body.put("messages", messages);
        body.put("temperature", temperature);
        return body;
    }

    private String extractContent(String responseBody) throws Exception {
        JsonNode root = objectMapper.readTree(responseBody);
        String content = root
                .path("choices")
                .path(0)
                .path("message")
                .path("content")
                .asText(null);

        if (content == null || content.isBlank()) {
            throw new RuntimeException("OpenAI response did not contain choices[0].message.content");
        }
        return content;
    }

    private boolean isApiKeyConfigured() {
        return openaiApiKey != null
                && !openaiApiKey.isBlank()
                && !openaiApiKey.contains("${")
                && !openaiApiKey.equalsIgnoreCase("null");
    }
}
