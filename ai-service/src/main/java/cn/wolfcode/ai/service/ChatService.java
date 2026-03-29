package cn.wolfcode.ai.service;

import cn.wolfcode.ai.domain.ChatRequest;
import cn.wolfcode.ai.domain.ChatResponse;
import cn.wolfcode.ai.domain.IntentType;
import cn.wolfcode.ai.domain.SessionState;
import cn.wolfcode.ai.service.recommend.RecommendSlotExtractor;
import cn.wolfcode.ai.service.recommend.StateStore;
import cn.wolfcode.ai.service.handler.ChatHandlers;
import cn.wolfcode.ai.service.llm.LlmIntentClassifier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


@Service
@RequiredArgsConstructor
@Slf4j
public class ChatService {

    private final LlmIntentClassifier intentClassifier;
    private final RecommendSlotExtractor slotExtractor;
    private final StateStore stateStore;
    private final ChatHandlers chatHandlers;

    public ChatResponse chat(ChatRequest request) {
        String question = safeTrim(request.getQuestion());
        String sessionId = request.getSessionId();
        String conversationId = request.getConversationId();
        log.info("[SERVICE!!!] conversationId={}", request.getConversationId());
        if (question.isBlank()) {
            return new ChatResponse("请输入您的问题。", sessionId, conversationId);
        }

        SessionState state = stateStore.getOrCreate(sessionId);
        IntentType intent = resolveIntent(question, state);

        String answer = switch (intent) {
            case ORDER_QUERY -> {
                log.info("[SERVICE!!!--intent] conversationId={}", request.getConversationId());
                resetRecommendState(state);
                resetAfterSaleState(state);
                state.setCurrentIntent(IntentType.ORDER_QUERY);
                stateStore.save(state);
                yield chatHandlers.handleOrder(question, conversationId);
            }
            case LOGISTICS_QUERY -> {
                resetRecommendState(state);
                resetAfterSaleState(state);
                state.setCurrentIntent(IntentType.LOGISTICS_QUERY);
                stateStore.save(state);
                yield chatHandlers.handleLogistics(question, conversationId);
            }
            case AFTER_SALE -> {
                resetRecommendState(state);
                state.setCurrentIntent(IntentType.AFTER_SALE);
                stateStore.save(state);
                yield chatHandlers.handleAfterSale(question, sessionId, conversationId);
            }
            case RECOMMENDATION -> handleRecommendation(question, conversationId, state);
            case SMALL_TALK -> {
                resetRecommendState(state);
                resetAfterSaleState(state);
                state.setCurrentIntent(IntentType.SMALL_TALK);
                stateStore.save(state);
                yield chatHandlers.handleChitchat(question, conversationId);
            }
        };

        return new ChatResponse(answer, sessionId, conversationId);
    }

    private IntentType resolveIntent(String question, SessionState state) {
        if (isRecommendationInProgress(state)) {
            return IntentType.RECOMMENDATION;
        }
        if (isAfterSaleClarifying(state)) {
            return IntentType.AFTER_SALE;
        }
        return intentClassifier.classify(question);
    }

    private boolean isAfterSaleClarifying(SessionState state) {
        return state != null
                && state.getCurrentIntent() == IntentType.AFTER_SALE
                && state.isAfterSaleClarifying();
    }

    private String handleRecommendation(String question,
                                        String conversationId,
                                        SessionState state) {
        state.setCurrentIntent(IntentType.RECOMMENDATION);

        Map<String, Object> slots = slotExtractor.extract(
                question,
                state.getRecommendSlots(),
                conversationId
        );
        state.setRecommendSlots(slots);

        boolean hasBudget = hasMeaningfulValue(slots.get("budget"));
        boolean hasUsage = hasMeaningfulValue(slots.get("usage"));

        // 1. 核心槽位齐全，直接推荐
        if (hasBudget && hasUsage) {
            state.setRecommendAwaitingSlot(null);
            stateStore.save(state);

            String answer = chatHandlers.handleRecommendWithSlots(question, conversationId, slots);

            resetRecommendState(state);
            stateStore.save(state);
            return answer;
        }

        // 2. 用户明确表示接受模糊推荐，直接兜底
        if (slotExtractor.acceptsFallback(question)) {
            state.setRecommendAwaitingSlot(null);
            stateStore.save(state);

            String answer = chatHandlers.handleRecommendFallback(question, conversationId, slots);

            resetRecommendState(state);
            stateStore.save(state);
            return answer;
        }

        // 3. 达到最大追问次数，直接兜底
        if (state.getRecommendAskCount() >= state.getRecommendMaxAskCount()) {
            state.setRecommendAwaitingSlot(null);
            stateStore.save(state);

            String answer = chatHandlers.handleRecommendFallback(question, conversationId, slots);

            resetRecommendState(state);
            stateStore.save(state);
            return answer;
        }

        // 4. 聚合追问
        state.setRecommendAskCount(state.getRecommendAskCount() + 1);
        state.setRecommendAwaitingSlot("recommend_info");
        stateStore.save(state);

        return buildRecommendFollowUpQuestion(hasBudget, hasUsage);
    }

    private boolean isRecommendationInProgress(SessionState state) {
        return state != null
                && state.getCurrentIntent() == IntentType.RECOMMENDATION
                && state.getRecommendAwaitingSlot() != null;
    }

    private void resetRecommendState(SessionState state) {
        if (state == null) return;
        state.setRecommendAwaitingSlot(null);
        state.setRecommendSlots(new HashMap<>());
        state.setRecommendAskCount(0);
    }

    private boolean hasMeaningfulValue(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof String str) {
            return !str.trim().isEmpty();
        }
        return true;
    }

    private String buildRecommendFollowUpQuestion(boolean hasBudget, boolean hasUsage) {
        List<String> parts = new ArrayList<>();

        if (!hasBudget) {
            parts.add("预算大概是多少");
        }
        if (!hasUsage) {
            parts.add("主要用途是办公、游戏还是综合使用");
        }

        return "为了更准确地推荐，想再了解一下：" +
                String.join("；", parts) +
                "。如果暂时不确定，也可以直接说“随便推荐”或“都可以”。";
    }

    private void resetAfterSaleState(SessionState state) {
        if (state == null) return;
        state.setAfterSaleClarifying(false);
        state.setLastAfterSaleQuestion(null);
    }
    private String safeTrim(String s) {
        return s == null ? "" : s.trim();
    }
}