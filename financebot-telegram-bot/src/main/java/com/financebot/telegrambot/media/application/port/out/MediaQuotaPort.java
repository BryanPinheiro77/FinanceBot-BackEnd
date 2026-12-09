package com.financebot.telegrambot.media.application.port.out;

public interface MediaQuotaPort {
    String acquire(Long telegramId);
    void release(String lease);
}
