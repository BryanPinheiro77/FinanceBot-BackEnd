package com.financebot.security.telegram;

import com.financebot.security.ratelimit.RedisAuthRateLimitCounter;
import com.financebot.user.domain.User;
import com.financebot.user.repository.UserRepository;
import com.financebot.user.service.UserService;
import com.financebot.user.dto.request.TelegramLinkConfirmRequest;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:telegram_link_security;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
        "telegram.internal-token=test-internal",
        "app.auth-rate-limit.enabled=true",
        "financebot.recurring.scheduler.cron=-", "financebot.alerts.scheduler.cron=-",
        "financebot.alerts.publish-interval=86400000", "financebot.reminders.publish-interval=86400000"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TelegramLinkSecurityIntegrationTest {
    private static final String PATH = "/users/telegram/confirm-link";
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired UserService userService;
    @MockitoBean RedisAuthRateLimitCounter counter;

    @Test
    void clientePublicoComCodigoValidoNaoConsegueVincularTelegramArbitrario() throws Exception {
        User user = userWithCode();
        for (String token : new String[]{"", "incorrect"}) {
            mvc.perform(post(PATH).header("X-Internal-Service-Token", token)
                            .contentType(MediaType.APPLICATION_JSON).content(payload(123L)))
                    .andExpect(status().isUnauthorized());
        }
        assertThat(user.getTelegramId()).isNull();
        assertThat(user.getTelegramLinkCode()).isEqualTo("FIN-ABC123");
        verifyNoInteractions(counter);
    }

    @Test
    void botAutenticadoConfirmaUmaVezEReplayNaoAlteraDestino() throws Exception {
        User user = userWithCode();
        confirm(123L, 200);
        assertThat(user.getTelegramId()).isEqualTo(123L);
        assertThat(user.getTelegramLinkCode()).isNull();
        confirm(456L, 404);
        assertThat(user.getTelegramId()).isEqualTo(123L);
        verify(counter, times(2)).acquire(eq("telegramLink"), anyString(), any());
    }

    @Test
    void botAutenticadoNaoConfirmaCodigoExpiradoOuIdentidadeDeGrupo() throws Exception {
        User user = userWithCode();
        confirm(-100L, 400);
        confirm(0L, 400);
        user.setTelegramLinkCodeExpiresAt(LocalDateTime.now().minusMinutes(1));
        users.saveAndFlush(user);
        confirm(123L, 400);
        assertThat(user.getTelegramId()).isNull();
    }

    @Test
    void cotaExcedidaOuContadorIndisponivelImpedeVinculo() throws Exception {
        User user = userWithCode();
        when(counter.acquire(eq("telegramLink"), anyString(), any())).thenReturn(60L);
        mvc.perform(post(PATH).header("X-Internal-Service-Token", "test-internal")
                        .contentType(MediaType.APPLICATION_JSON).content(payload(123L)))
                .andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "60"));
        when(counter.acquire(eq("telegramLink"), anyString(), any()))
                .thenThrow(new DataAccessResourceFailureException("test"));
        confirm(123L, 503);
        assertThat(user.getTelegramId()).isNull();
        assertThat(user.getTelegramLinkCode()).isEqualTo("FIN-ABC123");
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void confirmacoesConcorrentesConsomemOCodigoUmaUnicaVez() throws Exception {
        User user = userWithCode();
        try (var executor = Executors.newFixedThreadPool(2)) {
            CountDownLatch start = new CountDownLatch(1);
            var first = executor.submit(() -> concurrentConfirm(start, 123L));
            var second = executor.submit(() -> concurrentConfirm(start, 456L));
            start.countDown();
            int successes = first.get(10, TimeUnit.SECONDS) + second.get(10, TimeUnit.SECONDS);
            assertThat(successes).isEqualTo(1);
            User saved = users.findById(user.getId()).orElseThrow();
            assertThat(saved.getTelegramId()).isIn(123L, 456L);
            assertThat(saved.getTelegramLinkCode()).isNull();
        } finally {
            users.deleteById(user.getId());
        }
    }

    private int concurrentConfirm(CountDownLatch start, long telegramId) throws Exception {
        start.await();
        try {
            userService.confirmTelegramLink(new TelegramLinkConfirmRequest("FIN-ABC123", telegramId, null));
            return 1;
        } catch (EntityNotFoundException exception) {
            return 0;
        }
    }

    private void confirm(long telegramId, int status) throws Exception {
        mvc.perform(post(PATH).header("X-Internal-Service-Token", "test-internal")
                        .contentType(MediaType.APPLICATION_JSON).content(payload(telegramId)))
                .andExpect(status().is(status));
    }

    private String payload(long telegramId) {
        return "{\"linkCode\":\"FIN-ABC123\",\"telegramId\":" + telegramId + "}";
    }

    private User userWithCode() {
        User user = new User();
        user.setName("Pessoa de teste");
        user.setEmail("link-security@example.test");
        user.setPassword("unused-test-password");
        user.setTelegramLinkCode("FIN-ABC123");
        user.setTelegramLinkCodeExpiresAt(LocalDateTime.now().plusMinutes(5));
        return users.saveAndFlush(user);
    }
}
