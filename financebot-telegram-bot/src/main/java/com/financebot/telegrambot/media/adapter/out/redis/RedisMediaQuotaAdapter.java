package com.financebot.telegrambot.media.adapter.out.redis;

import com.financebot.telegrambot.media.application.port.out.MediaQuotaPort;
import com.financebot.telegrambot.media.config.MediaSecurityProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class RedisMediaQuotaAdapter implements MediaQuotaPort {
    private static final String PREFIX = "financebot:{media-security}:";
    private static final String LEASES = PREFIX + "leases";
    private static final DefaultRedisScript<Long> ACQUIRE = new DefaultRedisScript<>();
    static {
        ACQUIRE.setLocation(new ClassPathResource("redis/media-acquire.lua"));
        ACQUIRE.setResultType(Long.class);
    }
    private final StringRedisTemplate redis;
    private final MediaSecurityProperties properties;

    public String acquire(Long telegramId) {
        String user = digest(telegramId.toString());
        String lease = UUID.randomUUID().toString();
        Long allowed = redis.execute(ACQUIRE, List.of(PREFIX + user + ":minute", PREFIX + user + ":day",
                        PREFIX + "global-day", PREFIX + "budget", LEASES),
                Integer.toString(properties.userPerMinute()), Integer.toString(properties.userPerDay()),
                Integer.toString(properties.globalPerDay()), Integer.toString(properties.maxConcurrent()),
                Long.toString(properties.dailyBudgetCents()), Long.toString(properties.reservationCents()), lease);
        if (allowed == null) throw new IllegalStateException("Contador de mídia indisponível");
        return allowed == 1 ? lease : null;
    }

    public void release(String lease) { redis.opsForZSet().remove(LEASES, lease); }

    private String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 indisponível", exception);
        }
    }
}
