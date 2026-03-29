package cn.wolfcode.ai.service.handler;

import cn.wolfcode.ai.domain.IntentType;
import cn.wolfcode.ai.domain.dto.AiOrderSimpleDTO;
import cn.wolfcode.ai.domain.dto.Result;
import cn.wolfcode.ai.feign.OrderQueryFeignClient;
import cn.wolfcode.ai.prompt.PromptLibrary;
import cn.wolfcode.ai.service.AfterSaleRagService;
import cn.wolfcode.ai.service.llm.AiGateway;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChatHandlers {

    private static final String MODEL = "default";

    private final AiGateway aiGateway;
    private final PromptLibrary promptLibrary;
    private final AfterSaleRagService afterSaleRagService;
    private final OrderQueryFeignClient orderQueryFeignClient;
    private final ObjectMapper objectMapper;

    public String handleAfterSale(String question, String sessionId, String conversationId) {
        return afterSaleRagService.handleAfterSale(question, sessionId, conversationId);
    }
    public String handleOrder(String question, String conversationId) {
        log.info("[SERVICE!!!--intent] conversationId={}", conversationId);
        String systemPrompt = promptLibrary.getSystemPrompt(IntentType.ORDER_QUERY);

        try {
            Matcher matcher = Pattern.compile("(?<!\\d)1\\d{10}(?!\\d)").matcher(question);
            if (!matcher.find()) {
                return "请提供下单手机号，便于我帮您查询订单信息。";
            }

            Long phone = Long.parseLong(matcher.group());

            String keyword = null;
            String[] candidates = {
                    "耳机", "手机", "手表", "跑步机", "热水器", "鼠标", "笔记本", "电脑",
                    "充电宝", "充电器", "华为", "苹果", "Apple", "小米", "美的", "VAIO"
            };
            for (String c : candidates) {
                if (question.contains(c)) {
                    keyword = c;
                    break;
                }
            }

            Result<List<AiOrderSimpleDTO>> result =
                    (keyword != null && !keyword.isBlank())
                            ? orderQueryFeignClient.queryByPhoneAndKeyword(phone, keyword)
                            : orderQueryFeignClient.queryByPhone(phone);

            if (result == null || result.getData() == null || result.getData().isEmpty()) {
                return "未查询到相关订单，请确认手机号或商品信息是否正确。";
            }

            String orderJson = objectMapper.writeValueAsString(result.getData());

            String userPrompt = """
                用户问题：%s
                
                系统查询到的订单信息（JSON）：
                %s
                
                要求：
                1. 基于给定订单信息直接回答
                2. 优先结合用户问题，若有多条订单，优先选择商品名称最相关或时间最近的一条进行说明
                3. 语气自然、简洁
                4. 如果信息不足，只说明当前已知信息，不要编造
                5. 回答请使用简洁自然的纯文本，不要使用 Markdown 格式，不要出现 **、###、``` 等符号。
                """.formatted(question, orderJson);

            return aiGateway.callText(
                    MODEL,
                    systemPrompt,
                    userPrompt,
                    conversationId,
                    "order_answer",
                    () -> "暂时无法查询订单信息，请稍后再试。"
            );
        } catch (Exception e) {
            return "暂时无法查询订单信息，请稍后再试。";
        }
    }

    public String handleLogistics(String question, String conversationId) {
        String systemPrompt = promptLibrary.getSystemPrompt(IntentType.LOGISTICS_QUERY);

        try {
            Matcher matcher = Pattern.compile("(?<!\\d)1\\d{10}(?!\\d)").matcher(question);
            if (!matcher.find()) {
                return "请提供下单手机号，便于我帮您查询订单信息。";
            }

            Long phone = Long.parseLong(matcher.group());

            String keyword = null;
            String[] candidates = {
                    "耳机", "手机", "手表", "跑步机", "热水器", "鼠标", "笔记本", "电脑",
                    "充电宝", "充电器", "华为", "苹果", "Apple", "小米", "美的", "VAIO"
            };
            for (String c : candidates) {
                if (question.contains(c)) {
                    keyword = c;
                    break;
                }
            }

            Result<List<AiOrderSimpleDTO>> result =
                    (keyword != null && !keyword.isBlank())
                            ? orderQueryFeignClient.queryByPhoneAndKeyword(phone, keyword)
                            : orderQueryFeignClient.queryByPhone(phone);

            if (result == null || result.getData() == null || result.getData().isEmpty()) {
                return "未查询到相关订单，请确认手机号或商品信息是否正确。";
            }

            String orderJson = objectMapper.writeValueAsString(result.getData());

            String userPrompt = """
                用户问题：%s
                
                系统查询到的订单信息（JSON）：
                %s
                
                要求：
                1. 当前系统仅查询到订单信息，未提供真实快递公司、运单号、物流轨迹
                2. 请基于订单状态回答物流相关问题
                3. 如果订单未发货，就明确说明尚未发货
                4. 如果订单已发货或已完成，只能说明已进入发货/配送流程，不要编造快递公司、运单号、物流节点和预计送达时间
                5. 若有多条订单，优先选择商品名称最相关或时间最近的一条进行说明
                6. 用客服口吻，简洁回答
                """.formatted(question, orderJson);

            return aiGateway.callText(
                    MODEL,
                    systemPrompt,
                    userPrompt,
                    conversationId,
                    "logistics_answer",
                    () -> "暂时无法查询物流信息，请稍后再试。"
            );
        } catch (Exception e) {
            return "暂时无法查询物流信息，请稍后再试。";
        }
    }


    public String handleRecommend(String question, String conversationId) {
        String systemPrompt = promptLibrary.getSystemPrompt(IntentType.RECOMMENDATION);

        return aiGateway.callText(
                MODEL,
                systemPrompt,
                question,
                conversationId,
                "recommend_answer",
                () -> "暂时无法给出推荐，请稍后再试。"
        );
    }

    public String handleRecommendWithSlots(String question, String conversationId, Map<String, Object> slots) {
        String systemPrompt = promptLibrary.getSystemPrompt(IntentType.RECOMMENDATION);

        String slotsJson = String.valueOf(slots);

        String userPrompt = """
        用户需求：%s
        已收集偏好（JSON）：%s
        
        要求：
        1. 输出不超过 180 字
        2. 给出 3 条推荐方向
        3. 每条推荐方向简洁明确
        4. 优先结合预算和用途进行推荐
        5. 不要编造具体商品型号，除非输入中已有
        """.formatted(question, slotsJson);

        return aiGateway.callText(
                MODEL,
                systemPrompt,
                userPrompt,
                conversationId,
                "recommend_with_slots_answer",
                () -> "已收到您的需求，但暂时无法生成推荐结果。"
        );
    }
    public String handleRecommendFallback(String question, String conversationId, Map<String, Object> slots) {
        String systemPrompt = promptLibrary.getSystemPrompt(IntentType.RECOMMENDATION);

        String slotsJson = String.valueOf(slots);

        String userPrompt = """
            用户需求：%s
            已收集偏好（JSON）：%s

            当前不能继续追问用户。
            你需要基于已有信息直接给出兜底推荐。

            要求：
            1. 输出不超过 180 字
            2. 给出 3 条推荐方向
            3. 若已有预算信息，则按预算档位推荐
            4. 若已有用途信息，则按用途推荐
            5. 若信息不足，给出稳妥、通用的推荐方向
            6. 不要再次追问用户
            7. 不要编造具体商品型号，除非输入中已有
            """.formatted(question, slotsJson);

        return aiGateway.callText(
                MODEL,
                systemPrompt,
                userPrompt,
                conversationId,
                "recommend_fallback_answer",
                () -> "目前您的偏好信息还不够完整，先给您一些通用推荐方向：优先看主流价位，再结合主要用途选择合适产品。"
        );
    }
    public String handleChitchat(String question, String conversationId) {
        String systemPrompt = promptLibrary.getSystemPrompt(IntentType.SMALL_TALK);

        return aiGateway.callText(
                MODEL,
                systemPrompt,
                question,
                conversationId,
                "small_talk_answer",
                () -> "我在，请告诉我您想咨询订单、物流、售后，还是商品推荐。"
        );
    }
}