package com.betterprompt.betterpromptbyandyy2.generator;

import com.betterprompt.betterpromptbyandyy2.service.OpenAiChatClient;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiPromptGeneratorTest {

    @Test
    void generateReturnsClientText() throws Exception {
        OpenAiChatClient openAiChatClient = mock(OpenAiChatClient.class);
        when(openAiChatClient.chat(
                contains("generates sample prompts"),
                eq("Generate a CODING prompt with verbosity level HIGH."),
                eq(0.7)
        )).thenReturn("Generated prompt");
        AiPromptGenerator generator = new AiPromptGenerator(openAiChatClient);

        String result = generator.generate("CODING", "HIGH");

        assertThat(result).isEqualTo("Generated prompt");
        verify(openAiChatClient).chat(
                contains("generates sample prompts"),
                eq("Generate a CODING prompt with verbosity level HIGH."),
                eq(0.7)
        );
    }

    @Test
    void generateReturnsFailureMessageWhenClientThrows() throws Exception {
        OpenAiChatClient openAiChatClient = mock(OpenAiChatClient.class);
        when(openAiChatClient.chat(
                contains("generates sample prompts"),
                eq("Generate a DEBUG prompt with verbosity level LOW."),
                eq(0.7)
        )).thenThrow(new RuntimeException("OpenAI returned 401: unauthorized"));
        AiPromptGenerator generator = new AiPromptGenerator(openAiChatClient);

        String result = generator.generate("DEBUG", "LOW");

        assertThat(result).isEqualTo("AI generation failed: OpenAI returned 401: unauthorized");
    }
}
