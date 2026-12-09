package com.financebot.telegram.dto.request;

import com.financebot.transaction.domain.installment.InstallmentPlanFactory;
import jakarta.validation.constraints.Max;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateInstallmentTransactionFromTelegramRequest(
        Long telegramId,
        BigDecimal totalAmount,
        String description,
        LocalDate firstInstallmentDate,
        String accountName,
        String categoryName,
        @Max(InstallmentPlanFactory.MAX_INSTALLMENTS)
        Integer totalInstallments
) {
}
