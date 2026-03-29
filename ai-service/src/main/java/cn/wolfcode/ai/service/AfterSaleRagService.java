package cn.wolfcode.ai.service;

import cn.wolfcode.ai.domain.IntentType;
import cn.wolfcode.ai.domain.SessionState;
import cn.wolfcode.ai.service.llm.AiGateway;
import cn.wolfcode.ai.service.recommend.StateStore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.document.Document;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class AfterSaleRagService {

    private static final String MODEL = "default";

    private final VectorStore vectorStore;
    private final AiGateway aiGateway;
    private final StateStore stateStore;

    public String handleAfterSale(String question, String sessionId, String conversationId) {
        SessionState state = stateStore.getOrCreate(sessionId);
        state.setCurrentIntent(IntentType.AFTER_SALE);
        state.setLastAfterSaleQuestion(question);

        // 1. 向量召回
        List<Document> candidates = vectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(question)
                        .topK(8)
                        .build()
        );

        if (candidates == null || candidates.isEmpty()) {
            state.setCurrentIntent(IntentType.AFTER_SALE);
            state.setAfterSaleClarifying(false);
            stateStore.save(state);
            return "抱歉，我没有找到相关的售后规则，建议您补充商品类型、是否签收、是否拆封等信息，或联系人工客服。";
        }

        List<String> retrievedRuleIds = candidates.stream()
                .map(this::extractRuleId)
                .filter(Objects::nonNull)
                .toList();

        log.info("[AFTER_SALE_RAG] retrieved_rule_ids={}", retrievedRuleIds);

        // 2. LLM 重排：给 ID + 标题 + 适用条件 + 结论摘要
        String candidateText = candidates.stream()
                .map(this::buildRerankSnippet)
                .collect(Collectors.joining("\n"));

        String rerankSystem = """
                你是电商售后规则重排器。
                请根据用户问题，从候选规则中选出最相关的规则ID，按相关性从高到低输出。
                
                输出要求：
                1. 只输出规则ID，用英文逗号分隔
                2. 最多输出3个
                3. 如果都不相关，输出 NONE
                4. 禁止输出解释、禁止输出 Markdown
                """;

        String rerankUser = """
                用户问题：
                %s
                
                候选规则：
                %s
                """.formatted(question, candidateText);

        String ids = aiGateway.callText(
                MODEL,
                rerankSystem,
                rerankUser,
                conversationId,
                "after_sale_rerank",
                () -> "NONE"
        ).trim();

        if (ids.isBlank() || ids.equalsIgnoreCase("NONE")) {
            state.setCurrentIntent(IntentType.AFTER_SALE);
            state.setAfterSaleClarifying(false);
            stateStore.save(state);
            return "当前规则未覆盖您的问题，建议联系人工客服处理。";
        }

        List<Document> topDocs = rerankPick(ids, candidates);
        List<String> rerankedRuleIds = topDocs.stream()
                .map(this::extractRuleId)
                .filter(Objects::nonNull)
                .toList();

        log.info("[AFTER_SALE_RAG] reranked_rule_ids={}", rerankedRuleIds);

        if (topDocs.isEmpty()) {
            state.setCurrentIntent(IntentType.AFTER_SALE);
            state.setAfterSaleClarifying(false);
            stateStore.save(state);
            return "当前规则未覆盖您的问题，建议联系人工客服处理。";
        }

        // 3. 规则上下文
        String kbContext = topDocs.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n\n---\n\n"));

        // 4. 生成收缩后的决策 JSON
        String decisionSystem = """
                你是电商平台售后规则决策助手。
                你只能依据提供的【售后规则】做判断，禁止编造规则。
                
                你必须输出严格 JSON，字段如下：
                {
                  "decision": "ANSWER" | "CLARIFY" | "ESCALATE",
                  "clarify_question": "若需要补充信息，在这里提问；否则为空字符串",
                  "internal_conclusion": "仅供系统内部记录，可引用规则ID、适用条件、结论、判断依据",
                  "customer_answer": "给用户的最终答复；若不是 ANSWER，可为空字符串",
                  "confidence": 0.0
                }
                
                决策规则：
                1. 若已有规则足以直接回答，decision=ANSWER
                2. 若规则可能相关，但缺少关键信息才能判断，decision=CLARIFY
                3. 若规则明显不覆盖，或无法可靠判断，decision=ESCALATE
                4. 若 decision=CLARIFY，clarify_question 必须具体，优先追问：是否签收、是否拆封、商品类型、是否激活、是否人为损坏
                5. 若 decision=ESCALATE，confidence 必须 < 0.4
                6. 若 decision=ANSWER，customer_answer 必须简洁，包含：结论 + 建议操作
                7. 禁止输出 Markdown，禁止输出任何 JSON 以外的内容
                """;

        String decisionUser = """
                【售后规则】
                %s
                
                【用户问题】
                %s
                """.formatted(kbContext, question);

        AfterSaleDecisionResult result = aiGateway.callJson(
                MODEL,
                decisionSystem,
                decisionUser,
                conversationId,
                AfterSaleDecisionResult.class,
                "after_sale_decision",
                () -> AfterSaleDecisionResult.escalate("规则解析失败")
        );

        log.info("[AFTER_SALE_RAG] internal_conclusion={}", shortStr(result.getInternalConclusion()));
        log.info("[AFTER_SALE_RAG] decision={}, confidence={}", result.getDecision(), result.getConfidence());

        // 5. 决策分发
        if ("CLARIFY".equalsIgnoreCase(result.getDecision())) {
            state.setCurrentIntent(IntentType.AFTER_SALE);
            state.setAfterSaleClarifying(true);
            stateStore.save(state);

            String q = safe(result.getClarifyQuestion());
            if (!q.isBlank()) {
                return q;
            }
            return "为了更准确判断，请补充一下：商品是否已签收、是否拆封，以及商品类型。";
        }

        if ("ESCALATE".equalsIgnoreCase(result.getDecision()) || result.getConfidence() < 0.4) {
            state.setAfterSaleClarifying(false);
            stateStore.save(state);
            return "当前规则未能覆盖您的情况，建议联系人工客服进一步处理。";
        }

        // ANSWER
        String answer = safe(result.getCustomerAnswer());
        if (answer.isBlank()) {
            state.setCurrentIntent(IntentType.AFTER_SALE);
            state.setAfterSaleClarifying(false);
            stateStore.save(state);
            return "当前规则未能覆盖您的情况，建议联系人工客服进一步处理。";
        }

        state.setAfterSaleClarifying(false);
        stateStore.save(state);
        return answer;
    }

    private String buildRerankSnippet(Document d) {
        String text = d.getText();
        return """
                ID: %s
                标题: %s
                适用条件: %s
                结论: %s
                """.formatted(
                safe(extractLineValue(text, "规则ID:")),
                safe(extractLineValue(text, "标题:")),
                safe(extractLineValue(text, "适用条件:")),
                safe(extractLineValue(text, "结论:"))
        );
    }

    private List<Document> rerankPick(String ids, List<Document> candidates) {
        List<String> idList = Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .limit(3)
                .toList();

        Map<String, Document> map = new LinkedHashMap<>();
        for (Document d : candidates) {
            String rid = extractRuleId(d);
            if (rid != null && !rid.isBlank()) {
                map.put(rid.trim(), d);
            }
        }

        return idList.stream()
                .map(map::get)
                .filter(Objects::nonNull)
                .toList();
    }

    private String extractRuleId(Document d) {
        return extractLineValue(d.getText(), "规则ID:");
    }

    private String extractLineValue(String text, String prefix) {
        if (text == null) return null;
        for (String line : text.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.startsWith(prefix)) {
                return trimmed.substring(prefix.length()).trim();
            }
        }
        return null;
    }

    private String shortStr(String s) {
        if (s == null) return "null";
        s = s.replaceAll("\\s+", " ").trim();
        return s.length() <= 300 ? s : s.substring(0, 300) + "...";
    }

    private String safe(String s) {
        return s == null ? "" : s.trim();
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AfterSaleDecisionResult {

        @JsonProperty("decision")
        private String decision;

        @JsonProperty("clarify_question")
        private String clarifyQuestion;

        @JsonProperty("internal_conclusion")
        private String internalConclusion;

        @JsonProperty("customer_answer")
        private String customerAnswer;

        @JsonProperty("confidence")
        private double confidence;

        public static AfterSaleDecisionResult escalate(String reason) {
            return new AfterSaleDecisionResult(
                    "ESCALATE",
                    "",
                    reason,
                    "",
                    0.0
            );
        }
    }
    //测试代码
    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public class RetrievalEvalResult {
        private List<String> retrievedRuleIds; // 原始召回 topK
        private List<String> rerankedRuleIds;  // rerank 后 top3
    }
    public RetrievalEvalResult retrieveAndRerank(String question, String conversationId) {
        List<Document> candidates = vectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(question)
                        .topK(8)
                        .build()
        );

        if (candidates == null || candidates.isEmpty()) {
            return new RetrievalEvalResult(Collections.emptyList(), Collections.emptyList());
        }

        List<String> retrievedRuleIds = candidates.stream()
                .map(this::extractRuleId)
                .filter(Objects::nonNull)
                .toList();

        String candidateText = candidates.stream()
                .map(this::buildRerankSnippet)
                .collect(Collectors.joining("\n"));

        String rerankSystem = """
            你是电商售后规则重排器。
            请根据用户问题，从候选规则中选出最相关的规则ID，按相关性从高到低输出。

            输出要求：
            1. 只输出规则ID，用英文逗号分隔
            2. 最多输出3个
            3. 如果都不相关，输出 NONE
            4. 禁止输出解释、禁止输出 Markdown
            """;

        String rerankUser = """
            用户问题：
            %s

            候选规则：
            %s
            """.formatted(question, candidateText);

        String ids = aiGateway.callText(
                MODEL,
                rerankSystem,
                rerankUser,
                conversationId,
                "after_sale_rerank_eval",
                () -> "NONE"
        ).trim();

        List<Document> topDocs = Collections.emptyList();
        if (!ids.isBlank() && !ids.equalsIgnoreCase("NONE")) {
            topDocs = rerankPick(ids, candidates);
        }

        List<String> rerankedRuleIds = topDocs.stream()
                .map(this::extractRuleId)
                .filter(Objects::nonNull)
                .toList();

        return new RetrievalEvalResult(retrievedRuleIds, rerankedRuleIds);
    }
}