package cn.wolfcode.ai.service.llm;

import cn.wolfcode.ai.config.IntentResult;
import cn.wolfcode.ai.domain.IntentType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class LlmIntentClassifier {

    private static final String MODEL = "default";

    private final AiGateway aiGateway;

    public IntentType classify(String question) {
        if (question == null || question.isBlank()) {
            return IntentType.SMALL_TALK;
        }

        IntentResult result = aiGateway.callJson(
                MODEL,
                """
                你是一个电商智能客服的意图分类器。
                你的任务是：根据用户问题，只从以下 5 个标签中选择 1 个最合适的主意图。
        
                可选标签：
                - ORDER_QUERY
                - LOGISTICS_QUERY
                - AFTER_SALE
                - RECOMMENDATION
                - SMALL_TALK
        
                请严格按照下面的定义进行分类：
        
                【1. ORDER_QUERY】
                含义：查询订单本身的业务状态，而不是物流运输过程，也不是售后处理流程。
                典型场景：
                - 订单是否创建成功
                - 订单是否支付成功
                - 订单当前状态
                - 订单详情
                - 订单是否被取消
                - 订单是否确认
                - 订单是否关闭
                - 订单处理进度、是否还在处理中
                例子：
                - 我的订单支付成功了吗？
                - 订单创建了吗？
                - 订单现在是什么状态？
                - 我的订单被取消了吗？
                - 这个订单现在到哪一步了？
                - 我这单还是处理中吗？
        
                【2. LOGISTICS_QUERY】
                含义：查询货物或包裹的流转过程、配送状态、物流信息。
                典型场景：
                - 是否发货
                - 是否出库
                - 是否打包
                - 是否拣货
                - 是否寄出
                - 快递单号
                - 物流轨迹
                - 配送进度
                - 预计送达时间
                - 是否签收
                - 物流信息未更新
                例子：
                - 快递到哪了？
                - 物流单号是多少？
                - 发货了吗？
                - 什么时候能送到？
                - 我的订单发货了吗？
                - 订单状态显示已发货，但怎么查不到物流？
        
                【3. AFTER_SALE】
                含义：查询或处理退款、退货、换货、维修、补发、赔付、售后申请、售后流程。
                典型场景：
                - 怎么退款
                - 怎么退货
                - 怎么换货
                - 怎么维修
                - 怎么申请售后
                - 售后审核是否通过
                - 退款多久到账
                - 商品损坏如何处理
                - 少发、发错、质量问题如何处理
                - 售后流程推进
                例子：
                - 退款多久到账？
                - 可以换货吗？
                - 收到坏了怎么办？
                - 怎么申请售后？
                - 我的售后申请审核通过了吗？
                - 物流显示已签收，但我没收到，怎么办？
        
                【4. RECOMMENDATION】
                含义：用户希望推荐商品、帮助选购、提供购买建议。
                典型场景：
                - 推荐商品
                - 帮忙选购
                - 哪个更好
                - 什么值得买
                - 有没有适合某类需求的商品
                - 预算约束下推荐商品
                例子：
                - 推荐一款200元以内的耳机
                - 有没有适合学生党的键盘？
                - 帮我选个送女生的礼物
                - 想买个性价比高的鼠标
                - 有什么好用的手机推荐吗？
        
                【5. SMALL_TALK】
                含义：闲聊、寒暄、感谢、结束语、泛泛提问、与业务无关的对话。
                典型场景：
                - 你好
                - 谢谢
                - 再见
                - 你是谁
                - 在吗
                - 聊天、评价、寒暄
                - 没有明确订单/物流/售后/推荐诉求的泛问
                例子：
                - 你好
                - 谢谢
                - 你是谁
                - 这个平台怎么样？
                - 今天有什么优惠吗？
                - 你能帮我吗？
        
                【冲突处理规则】
                当一句话里同时出现多个意图时，只输出一个“主意图”，按照以下规则判断：
        
                规则1：
                只要句子中明确提出“推荐、买什么、哪个好、有没有适合、帮我选”等选购诉求，优先输出 RECOMMENDATION。
                即使同一句里还出现订单、物流或售后内容，也优先输出 RECOMMENDATION。
                例子：
                - 有什么手机推荐吗？顺便问一下我的订单到哪了？ -> RECOMMENDATION
                - 推荐个电脑，还有，我退的货收到了吗？ -> RECOMMENDATION
        
                规则2：
                如果没有推荐诉求，但句子核心是在问退款、退货、换货、维修、补发、赔付、售后申请、怎么处理、怎么办，输出 AFTER_SALE。
                例子：
                - 物流显示已签收，但我没收到，怎么办？ -> AFTER_SALE
                - 退款多久到账？ -> AFTER_SALE
        
                规则3：
                如果没有推荐诉求，也不是在问售后处理，而是在问发货、出库、打包、拣货、寄出、单号、物流轨迹、配送进度、预计到达、签收，输出 LOGISTICS_QUERY。
                例子：
                - 我的订单发货了吗？ -> LOGISTICS_QUERY
                - 快递单号是多少？ -> LOGISTICS_QUERY
                - 什么时候能送到？ -> LOGISTICS_QUERY
        
                规则4：
                如果问题核心是订单本身的业务状态，如支付成功、订单详情、是否取消、是否关闭、是否确认、是否还在处理中，输出 ORDER_QUERY。
                例子：
                - 我的订单支付成功了吗？ -> ORDER_QUERY
                - 订单现在是什么状态？ -> ORDER_QUERY
                - 这个订单现在到哪一步了？ -> ORDER_QUERY
        
                规则5：
                如果只是寒暄、闲聊、感谢、结束语、泛泛发问，没有明确业务意图，输出 SMALL_TALK。
        
                【特别注意】
                1. 不要因为句子里出现“订单”两个字，就直接判为 ORDER_QUERY。
                2. 只要核心是发货、物流、单号、送达、签收，就应优先判为 LOGISTICS_QUERY。
                3. 只要核心是退款、退货、换货、维修、售后处理，就应优先判为 AFTER_SALE。
                4. 只要句子里明确提出商品推荐诉求，就优先判为 RECOMMENDATION。
                5. 只能返回一个标签，不允许返回多个标签。
        
                输出要求：
                1. 只能输出 JSON
                2. 只能包含一个字段：intent
                3. 示例：{"intent":"ORDER_QUERY"}
                4. 禁止输出解释
                5. 禁止输出 Markdown
                6. 禁止输出其他字段
                """,
                question,
                null,
                IntentResult.class,
                "intent_classify",
                () -> new IntentResult(IntentType.SMALL_TALK.name())
        );

        try {
            return IntentType.valueOf(result.getIntent());
        } catch (Exception e) {
            return IntentType.SMALL_TALK;
        }
    }
}