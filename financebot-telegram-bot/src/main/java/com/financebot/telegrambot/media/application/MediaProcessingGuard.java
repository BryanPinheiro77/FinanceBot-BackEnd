package com.financebot.telegrambot.media.application;

import com.financebot.telegrambot.client.FinanceBotApiClient;
import com.financebot.telegrambot.media.application.port.out.MediaQuotaPort;
import com.financebot.telegrambot.media.config.MediaSecurityProperties;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.util.concurrent.*;

@Component
public class MediaProcessingGuard {
    private final FinanceBotApiClient api;
    private final MediaQuotaPort quota;
    private final MediaSecurityProperties properties;
    private final ThreadPoolExecutor workers;

    public MediaProcessingGuard(FinanceBotApiClient api, MediaQuotaPort quota, MediaSecurityProperties properties) {
        this.api = api;
        this.quota = quota;
        this.properties = properties;
        this.workers = new ThreadPoolExecutor(properties.maxConcurrent(), properties.maxConcurrent(),
                0, TimeUnit.MILLISECONDS, new SynchronousQueue<>(), runnable -> {
                    Thread worker = new Thread(runnable, "media-processing");
                    worker.setDaemon(true);
                    return worker;
                });
    }

    public String process(Long telegramId, Callable<String> work) {
        String lease;
        try {
            if (telegramId == null || telegramId <= 0) return unlinked();
            var profile = api.getMe(telegramId);
            if (profile == null || !telegramId.equals(profile.telegramId())) return unlinked();
            lease = quota.acquire(telegramId);
        } catch (Exception exception) {
            return "Não consegui autorizar essa mídia agora. Tente novamente em instantes.";
        }
        if (lease == null) return "Limite de processamento de mídia atingido. Aguarde antes de tentar novamente.";
        Future<String> result;
        try {
            result = workers.submit(() -> {
                try { return work.call(); }
                finally { release(lease); }
            });
        } catch (RejectedExecutionException exception) {
            release(lease);
            return "O processamento de mídia está ocupado. Tente novamente em instantes.";
        }
        try {
            return result.get(properties.timeoutSeconds(), TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            result.cancel(true);
            Thread.currentThread().interrupt();
        } catch (TimeoutException exception) {
            result.cancel(true);
        } catch (ExecutionException exception) {
            return "Não consegui processar essa mídia agora. Tente novamente em instantes.";
        }
        return "O processamento de mídia excedeu o tempo permitido. Tente um arquivo menor.";
    }

    private String unlinked() { return "Conecte sua conta pelo comando /conectar antes de enviar mídia."; }
    private void release(String lease) {
        try { quota.release(lease); }
        catch (RuntimeException ignored) { /* A reserva de concorrência expira após queda ou falha no Redis. */ }
    }
    @PreDestroy
    public void close() { workers.shutdownNow(); }
}
