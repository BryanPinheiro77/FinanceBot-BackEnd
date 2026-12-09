package com.financebot.telegrambot.media.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("financebot.media.security")
public record MediaSecurityProperties(int userPerMinute, int userPerDay, int globalPerDay,
                                     int maxConcurrent, int timeoutSeconds,
                                     long dailyBudgetCents, long reservationCents) {
    public MediaSecurityProperties {
        if (userPerMinute < 1 || userPerMinute > 100_000 || userPerDay < 1 || userPerDay > 100_000
                || globalPerDay < 1 || globalPerDay > 1_000_000 || maxConcurrent < 1
                || maxConcurrent > 16 || timeoutSeconds < 1 || timeoutSeconds > 120
                || dailyBudgetCents < 1 || dailyBudgetCents > 1_000_000_000L || reservationCents < 1 || reservationCents > dailyBudgetCents) {
            throw new IllegalArgumentException("Limites de segurança de mídia inválidos");
        }
    }
}
