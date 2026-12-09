package com.financebot.reminder.application.event;

import java.time.LocalDate;

public record ReminderNotificationEvent(
        Long reminderId,
        Long telegramId,
        String description,
        LocalDate reminderDate,
        Long telegramLinkVersion
) {
    public ReminderNotificationEvent(Long reminderId, Long telegramId, String description, LocalDate reminderDate) {
        this(reminderId, telegramId, description, reminderDate, null);
    }
}
