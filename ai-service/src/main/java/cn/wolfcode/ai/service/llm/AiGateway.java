package cn.wolfcode.ai.service.llm;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.function.Supplier;

public interface AiGateway {

    String callText(
            String model,
            String system,
            String user,
            String conversationId,
            String purpose,
            Supplier<String> fallback
    );

    <T> T callJson(
            String model,
            String system,
            String user,
            String conversationId,
            Class<T> clazz,
            String purpose,
            Supplier<T> fallback
    );

    JsonNode callJsonTree(
            String model,
            String system,
            String user,
            String conversationId,
            String purpose,
            Supplier<JsonNode> fallback
    );
}