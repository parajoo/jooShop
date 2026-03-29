package cn.wolfcode.ai.webController;

import cn.wolfcode.ai.domain.ChatRequest;
import cn.wolfcode.ai.domain.ChatResponse;
import cn.wolfcode.ai.service.ChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
@Slf4j
public class ChatController {

    private final ChatService chatService;

    @PostMapping("/chat")
    public ChatResponse chat(@RequestBody ChatRequest req) {
        if (req.getSessionId() == null || req.getSessionId().isBlank()) {
            req.setSessionId("web-" + System.currentTimeMillis());
        }
        if (req.getConversationId() == null || req.getConversationId().isBlank()) {
            req.setConversationId(req.getSessionId());
        }
        log.info("[CONTROLLER!!!] conversationId={}", req.getConversationId());
        return chatService.chat(req);
    }
}