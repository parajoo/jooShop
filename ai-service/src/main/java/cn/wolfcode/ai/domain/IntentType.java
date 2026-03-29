package cn.wolfcode.ai.domain;

public enum IntentType {
    ORDER_QUERY,       // 订单相关：下单是否成功、订单详情
    LOGISTICS_QUERY,   // 物流相关：快递哪了、什么时候到
    AFTER_SALE,        // 售后：退货、退款、投诉
    RECOMMENDATION,    // 商品推荐：帮我选、想买什么
    SMALL_TALK         // 闲聊/其他
}