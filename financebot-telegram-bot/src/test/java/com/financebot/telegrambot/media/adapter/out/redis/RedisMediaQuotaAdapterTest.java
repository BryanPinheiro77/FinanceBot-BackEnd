package com.financebot.telegrambot.media.adapter.out.redis;

import com.financebot.telegrambot.media.config.MediaSecurityProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import java.util.ArrayList;
import java.util.concurrent.Executors;
import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class RedisMediaQuotaAdapterTest {
    @Container static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7").withExposedPorts(6379);
    private LettuceConnectionFactory connection;
    private StringRedisTemplate redis;
    @BeforeEach void setup() {
        connection = new LettuceConnectionFactory(REDIS.getHost(), REDIS.getMappedPort(6379));
        connection.afterPropertiesSet();
        redis = new StringRedisTemplate(connection);
        try (var client = connection.getConnection()) { client.serverCommands().flushDb(); }
    }
    @org.junit.jupiter.api.AfterEach void close() { connection.destroy(); }

    @Test void cotaPorUsuarioECompartilhadaEntreInstanciasSemReembolso() {
        var rules = new MediaSecurityProperties(1,20,100,2,30,2000,100);
        var first = new RedisMediaQuotaAdapter(redis, rules);
        var second = new RedisMediaQuotaAdapter(redis, rules);
        String lease = first.acquire(123L);
        assertThat(lease).isNotNull();
        first.release(lease);
        assertThat(second.acquire(123L)).isNull();
        assertThat(second.acquire(456L)).isNotNull();
        assertThat(redis.keys("financebot:{media-security}:*")).allSatisfy(key -> {
            assertThat(key).doesNotContain(":123:", ":456:");
            assertThat(redis.getExpire(key)).isPositive();
        });
    }

    @Test void orcamentoEConcorrenciaGlobaisImpedemNovaAdmissao() {
        var budget = new RedisMediaQuotaAdapter(redis, new MediaSecurityProperties(5,20,100,2,30,100,100));
        String lease = budget.acquire(123L);
        budget.release(lease);
        assertThat(budget.acquire(456L)).isNull();
    }

    @Test void cotaDiariaPorUsuarioIndependeDoLimitePorMinuto() {
        var quota = new RedisMediaQuotaAdapter(redis, new MediaSecurityProperties(5,1,100,2,30,2000,100));
        String lease = quota.acquire(123L);
        quota.release(lease);
        assertThat(quota.acquire(123L)).isNull();
        assertThat(quota.acquire(456L)).isNotNull();
    }

    @Test void limiteGlobalDiarioCompartilhaCotaEntreUsuarios() {
        var quota = new RedisMediaQuotaAdapter(redis, new MediaSecurityProperties(5,20,1,2,30,2000,100));
        String lease = quota.acquire(123L);
        quota.release(lease);
        assertThat(quota.acquire(456L)).isNull();
    }

    @Test void concorrenciaAtomicaPermiteSomenteDuasReservas() throws Exception {
        var quota = new RedisMediaQuotaAdapter(redis, new MediaSecurityProperties(100,100,100,2,30,10000,100));
        try (var executor = Executors.newFixedThreadPool(8)) {
            var calls = new ArrayList<java.util.concurrent.Callable<String>>();
            for (long id = 1; id <= 20; id++) {
                long user = id;
                calls.add(() -> quota.acquire(user));
            }
            int accepted = 0;
            for (var result : executor.invokeAll(calls)) if (result.get() != null) accepted++;
            assertThat(accepted).isEqualTo(2);
        }
    }

    @Test void reservaExpiradaRecuperaConcorrenciaSemReembolsarOrcamento() {
        var quota = new RedisMediaQuotaAdapter(redis, new MediaSecurityProperties(5,20,100,1,30,2000,100));
        String expired = quota.acquire(123L);
        assertThat(expired).isNotNull();
        assertThat(quota.acquire(456L)).isNull();
        redis.opsForZSet().add("financebot:{media-security}:leases", expired, 0);

        assertThat(quota.acquire(456L)).isNotNull();
        assertThat(redis.opsForValue().get("financebot:{media-security}:budget")).isEqualTo("200");
        assertThat(redis.opsForZSet().size("financebot:{media-security}:leases")).isEqualTo(1);
    }
}
