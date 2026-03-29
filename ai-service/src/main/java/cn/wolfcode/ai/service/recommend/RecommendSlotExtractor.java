package cn.wolfcode.ai.service.recommend;

import cn.wolfcode.ai.service.llm.AiGateway;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class RecommendSlotExtractor {

    private static final String MODEL = "default";

    private final AiGateway aiGateway;

    public Map<String, Object> extract(String question,
                                       Map<String, Object> currentSlots,
                                       String conversationId) {
        Map<String, Object> merged = currentSlots == null
                ? new HashMap<>()
                : new HashMap<>(currentSlots);

        if (question == null || question.isBlank()) {
            return merged;
        }

        JsonNode node = aiGateway.callJsonTree(
                MODEL,
                """
                你是一个商品推荐槽位抽取器。
                你不是意图分类器。
                你不是聊天助手。

                你的唯一任务：从用户输入中抽取推荐相关槽位。

                当前只允许输出以下两个字段：
                - budget
                - usage

                规则：
                1. 只能输出 JSON 对象
                2. 只能包含 budget 和 usage，禁止输出 intent、reason、message、explanation 等任何其他字段
                3. 用户没提到就不要输出该字段
                4. usage 只能规范化为以下四个值之一：
                   办公 / 游戏 / 综合 / 其他

                示例：
                {}
                {"budget":"3000元"}
                {"usage":"办公"}
                {"budget":"3000元","usage":"办公"}
                """,
                question,
                conversationId,
                "recommend_slot_extract",
                () -> null
        );

        if (node == null || !node.isObject()) {
            return merged;
        }

        JsonNode budgetNode = node.get("budget");
        if (budgetNode != null && !budgetNode.isNull()) {
            String budget = budgetNode.asText("").trim();
            if (!budget.isBlank()) {
                merged.put("budget", budget);
            }
        }

        JsonNode usageNode = node.get("usage");
        if (usageNode != null && !usageNode.isNull()) {
            String usage = usageNode.asText("").trim();
            if (!usage.isBlank()) {
                merged.put("usage", normalizeUsage(usage));
            }
        }

        return merged;
    }

    public boolean acceptsFallback(String question) {
        if (question == null || question.isBlank()) {
            return false;
        }

        String q = question.trim();
        return q.contains("随便")
                || q.contains("都行")
                || q.contains("都可以")
                || q.contains("无所谓")
                || q.contains("你看着推荐")
                || q.contains("你决定")
                || q.contains("没要求")
                || q.contains("不限");
    }

    private String normalizeUsage(String usage) {
        if (usage.contains("办公")) return "办公";
        if (usage.contains("游戏")) return "游戏";
        if (usage.contains("综合")) return "综合";
        return "其他";
    }
}