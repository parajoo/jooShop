package cn.wolfcode.ai.domain;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatResponse {
    private String answer;
    private String sessionId;
    private String conversationId;
    // 兼容旧代码：只传 answer
    public ChatResponse(String answer) {
        this.answer = answer;
    }

    // 可选：更直观的工厂方法
    public static ChatResponse of(String sessionId, String answer,String conversationId) {
        return new ChatResponse(answer, sessionId,conversationId);
    }
}

