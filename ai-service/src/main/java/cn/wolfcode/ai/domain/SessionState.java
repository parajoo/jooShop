package cn.wolfcode.ai.domain;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


@Data
public class SessionState {
    private String sessionId;

    // 当前会话主意图
    private IntentType currentIntent;

    // 推荐场景已收集槽位
    private Map<String, Object> recommendSlots = new HashMap<>();

    // 当前推荐是否处于补充信息阶段：recommend_info / null
    private String recommendAwaitingSlot;

    // 推荐多轮追问次数
    private int recommendAskCount = 0;

    // 推荐最大追问次数
    private int recommendMaxAskCount = 3;

    // 售后多轮澄清状态
    private boolean afterSaleClarifying;
    private String lastAfterSaleQuestion;
}