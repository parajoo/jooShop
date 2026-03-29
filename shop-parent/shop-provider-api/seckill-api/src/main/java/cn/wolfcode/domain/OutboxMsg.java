package cn.wolfcode.web.msg;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class OutboxMsg {
    public static final int NEW = 0;
    public static final int SENDING = 1;
    public static final int SENT = 2;
    public static final int DEAD = 3;

    private Long id;
    private String bizKey;
    private String topic;
    private String body;
    private Integer status;
    private Integer retryCount;
    private LocalDateTime nextRetryAt;
    private String lastError;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
