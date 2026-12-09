package com.financebot.telegrambot.reminder.application.port.out;

import java.time.LocalDate;
import com.financebot.telegrambot.dto.response.PendingReminderResponse;

public interface ReminderGateway {
    PendingReminderResponse authorizeDelivery(PendingReminderResponse reminder);
    void markReminderSent(Long reminderId);
    void releaseReminder(Long reminderId);
    void createReminder(Long telegramId, String description, LocalDate reminderDate,
                        Integer daysBefore, String recurringDescription);
}
