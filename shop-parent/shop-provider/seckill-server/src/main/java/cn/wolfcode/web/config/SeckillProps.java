package cn.wolfcode.util;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;


@ConfigurationProperties(prefix = "seckill")
@Data
public class SeckillProps {
    private LockMode lockMode = LockMode.V4_REDIS_PREDECR_DB_OPTIMISTIC;
}

