package com.financebot.telegram.dto.request;

import com.financebot.transaction.domain.installment.InstallmentPlanFactory;
import jakarta.validation.constraints.Max;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateExistingInstallmentTransactionFromTelegramRequest(
        Long telegramId,
        BigDecimal totalAmount,
        BigDecimal monthlyAmount,
        String description,
        LocalDate firstRemainingInstallmentDate,
        String accountName,
        String categoryName,
        @Max(InstallmentPlanFactory.MAX_INSTALLMENTS)
        Integer totalInstallments,
        Integer firstRemainingInstallmentNumber
) {
}