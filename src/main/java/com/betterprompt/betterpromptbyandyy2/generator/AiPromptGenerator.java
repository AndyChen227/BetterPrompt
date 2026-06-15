package com.betterprompt.betterpromptbyandyy2.generator;

import com.betterprompt.betterpromptbyandyy2.service.OpenAiChatClient;
import org.springframework.stereotype.Component;

/**
 * AiPromptGenerator — 使用 OpenAI gpt-4o-mini 动态生成测试用 prompt。
 */
@Component
public class AiPromptGenerator {

    private final OpenAiChatClient openAiChatClient;

    public AiPromptGenerator(OpenAiChatClient openAiChatClient) {
        this.openAiChatClient = openAiChatClient;
    }

    /**
     * 调用 OpenAI 生成一条测试用 prompt。
     *
     * @param taskType  任务类型：CODING / EXPLAIN / DEBUG / WRITING / COMPARE
     * @param verbosity 冗余程度：LOW / MEDIUM / HIGH
     * @return 生成的 prompt 文本；异常时返回 "AI generation failed: " + 错误信息
     */
    public String generate(String taskType, String verbosity) {
        try {
            // system prompt：全英文，要求生成英文 prompt，并按 verbosity 级别控制措辞风格
            String system =
                "You are an assistant that generates sample prompts for testing purposes. " +
                "Always write the generated prompt in English. " +
                "Match the verbosity level: " +
                "HIGH = include excessive greetings and filler words (e.g. 'Hi there!', 'I was wondering if you could possibly...'); " +
                "MEDIUM = include moderate politeness (e.g. 'Please', 'Could you'); " +
                "LOW = concise and direct, no pleasantries. " +
                "Output only the prompt itself, no explanations or extra text.";

            // user message：全英文，指定任务类型和冗余程度
            String user = "Generate a " + taskType + " prompt with verbosity level " + verbosity + ".";

            return openAiChatClient.chat(system, user, 0.7);
        } catch (Exception e) {
            // 保持 PromptGeneratorController 现有错误处理行为。
            return "AI generation failed: " + e.getMessage();
        }
    }
}
