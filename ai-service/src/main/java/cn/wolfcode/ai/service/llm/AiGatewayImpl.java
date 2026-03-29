package cn.wolfcode.ai.service.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

@Component
@RequiredArgsConstructor
@Slf4j
public class AiGatewayImpl implements AiGateway {

    private static final String DEFAULT_MODEL = "default";

    private final ChatClient chatClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String callText(String model,
                           String system,
                           String user,
                           String conversationId,
                           String purpose,
                           Supplier<String> fallback) {
        String actualModel = normalizeModel(model);
        try {
            log.info("[AI_GATEWAY] callText purpose={}, model={}, conversationId={}",
                    purpose, actualModel, conversationId);

            String raw = execute(system, user, conversationId);
            return (raw == null || raw.isBlank()) ? fallback.get() : raw;

        } catch (Exception e) {
            log.error("[AI_GATEWAY] callText failed. purpose={}, model={}, conversationId={}",
                    purpose, actualModel, conversationId, e);
            return fallback.get();
        }
    }

    @Override
    public <T> T callJson(String model,
                          String system,
                          String user,
                          String conversationId,
                          Class<T> clazz,
                          String purpose,
                          Supplier<T> fallback) {
        String actualModel = normalizeModel(model);
        try {
            log.info("[AI_GATEWAY] callJson purpose={}, model={}, conversationId={}, targetType={}",
                    purpose, actualModel, conversationId, clazz.getSimpleName());

            String raw = execute(system, user, conversationId);
            String cleaned = cleanJson(raw);

            log.info("[AI_GATEWAY] callJson raw purpose={} -> {}", purpose, raw);
            log.info("[AI_GATEWAY] callJson cleaned purpose={} -> {}", purpose, cleaned);

            return objectMapper.readValue(cleaned, clazz);

        } catch (Exception e) {
            log.error("[AI_GATEWAY] callJson failed. purpose={}, model={}, conversationId={}, targetType={}",
                    purpose, actualModel, conversationId, clazz.getSimpleName(), e);
            return fallback.get();
        }
    }

    @Override
    public JsonNode callJsonTree(String model,
                                 String system,
                                 String user,
                                 String conversationId,
                                 String purpose,
                                 Supplier<JsonNode> fallback) {
        String actualModel = normalizeModel(model);
        try {
            log.info("[AI_GATEWAY] callJsonTree purpose={}, model={}, conversationId={}",
                    purpose, actualModel, conversationId);

            String raw = execute(system, user, conversationId);
            String cleaned = cleanJson(raw);

            log.info("[AI_GATEWAY] callJsonTree raw purpose={} -> {}", purpose, raw);
            log.info("[AI_GATEWAY] callJsonTree cleaned purpose={} -> {}", purpose, cleaned);

            return objectMapper.readTree(cleaned);

        } catch (Exception e) {
            log.error("[AI_GATEWAY] callJsonTree failed. purpose={}, model={}, conversationId={}",
                    purpose, actualModel, conversationId, e);
            return fallback.get();
        }
    }

    private String execute(String system, String user, String conversationId) {
        ChatClient.ChatClientRequestSpec spec = chatClient.prompt()
                .system(system)
                .user(user);

        if (conversationId != null && !conversationId.isBlank()) {
            spec = spec.advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId));
        }

        return spec.call().content();
    }

    private String normalizeModel(String model) {
        return (model == null || model.isBlank()) ? DEFAULT_MODEL : model.trim();
    }

    private String cleanJson(String raw) {
        if (raw == null || raw.isBlank()) {
            return "{}";
        }

        String s = raw.trim()
                .replaceAll("(?i)```json", "")
                .replaceAll("(?i)```", "")
                .trim();

        int start = s.indexOf('{');
        if (start < 0) {
            return "{}";
        }

        int brace = 0;
        int end = -1;
        for (int i = start; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '{') brace++;
            else if (c == '}') {
                brace--;
                if (brace == 0) {
                    end = i;
                    break;
                }
            }
        }

        if (end > start) {
            return s.substring(start, end + 1);
        }

        return "{}";
    }
}
