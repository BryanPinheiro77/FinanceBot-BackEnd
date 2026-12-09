package com.financebot.telegrambot.media.application;

import com.financebot.telegrambot.client.FinanceBotApiClient;
import com.financebot.telegrambot.dto.response.UserProfileResponse;
import com.financebot.telegrambot.media.application.port.out.MediaQuotaPort;
import com.financebot.telegrambot.media.config.MediaSecurityProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class MediaProcessingGuardTest {
    private final FinanceBotApiClient api = mock(FinanceBotApiClient.class);
    private final MediaQuotaPort quota = mock(MediaQuotaPort.class);
    private MediaProcessingGuard guard;
    @BeforeEach void setup() {
        guard = new MediaProcessingGuard(api, quota, new MediaSecurityProperties(5,20,100,1,1,2000,100));
    }
    @AfterEach void close() { guard.close(); }

    @Test void semVinculoOuComFalhaDaApiNaoChegaAoProcessamento() throws Exception {
        Callable<String> work = mock(Callable.class);
        assertThat(guard.process(123L, work)).contains("Conecte");
        when(api.getMe(123L)).thenThrow(new IllegalStateException("offline"));
        assertThat(guard.process(123L, work)).contains("autorizar");
        verifyNoInteractions(quota, work);
    }

    @Test void cotaExcedidaOuRedisIndisponivelNaoIniciaProcessamento() throws Exception {
        linked();
        Callable<String> work = mock(Callable.class);
        assertThat(guard.process(123L, work)).contains("Limite");
        when(quota.acquire(123L)).thenThrow(new IllegalStateException("redis"));
        assertThat(guard.process(123L, work)).contains("autorizar");
        verifyNoInteractions(work);
    }

    @Test void processamentoAutorizadoLiberaConcorrenciaMasNaoReembolsaCota() {
        linked();
        when(quota.acquire(123L)).thenReturn("lease");
        assertThat(guard.process(123L, () -> "Preview")).isEqualTo("Preview");
        verify(quota).release("lease");
    }

    @Test void timeoutNaoLiberaVagaEnquantoTrabalhoNaoTermina() throws Exception {
        linked();
        when(quota.acquire(123L)).thenReturn("lease");
        CountDownLatch finish = new CountDownLatch(1);
        try {
            String response = guard.process(123L, () -> {
                boolean done = false;
                while (!done) {
                    try { done = finish.await(10, TimeUnit.MILLISECONDS); }
                    catch (InterruptedException ignored) { /* Simula parser que não aceita interrupção. */ }
                }
                return "tarde";
            });
            assertThat(response).contains("tempo permitido");
            verify(quota, never()).release("lease");
        } finally { finish.countDown(); }
        verify(quota, timeout(1000)).release("lease");
    }
    private void linked() {
        when(api.getMe(123L)).thenReturn(new UserProfileResponse(1L,"Teste","test@example.test",null,123L));
    }
}
