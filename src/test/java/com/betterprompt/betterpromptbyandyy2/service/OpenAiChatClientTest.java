package com.betterprompt.betterpromptbyandyy2.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenAiChatClientTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void chatBuildsRequestAndParsesContent() throws Exception {
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = """
                    {"choices":[{"message":{"content":"hello"}}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();

        try {
            String url = "http://localhost:" + server.getAddress().getPort() + "/v1/chat/completions";
            OpenAiChatClient client = new OpenAiChatClient(
                    "test-key",
                    url,
                    "gpt-4o-mini",
                    objectMapper,
                    HttpClient.newHttpClient()
            );

            String result = client.chat("system prompt", "user prompt", 0.0);

            JsonNode body = objectMapper.readTree(requestBody.get());
            assertThat(result).isEqualTo("hello");
            assertThat(authorization.get()).isEqualTo("Bearer test-key");
            assertThat(body.path("model").asText()).isEqualTo("gpt-4o-mini");
            assertThat(body.path("temperature").asDouble()).isEqualTo(0.0);
            assertThat(body.path("messages")).hasSize(2);
            assertThat(body.path("messages").path(0).path("role").asText()).isEqualTo("system");
            assertThat(body.path("messages").path(1).path("content").asText()).isEqualTo("user prompt");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void chatRejectsMissingApiKeyBeforeHttpCall() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.start();

        try {
            String url = "http://localhost:" + server.getAddress().getPort() + "/v1/chat/completions";
            OpenAiChatClient client = new OpenAiChatClient(
                    " ",
                    url,
                    "gpt-4o-mini",
                    objectMapper,
                    HttpClient.newHttpClient()
            );

            assertThatThrownBy(() -> client.chat("system", "user", 0.7))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("OPENAI_API_KEY is not configured");
        } finally {
            server.stop(0);
        }
    }
}
