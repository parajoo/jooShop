package cn.wolfcode.ai.domain;


import lombok.Data;

@Data
public class ChatRequest {
    private String question;
    // 前端生成一个 UUID 或者用登录用户 ID + 页面 tab ID
    private String sessionId;
    private String conversationId;
}