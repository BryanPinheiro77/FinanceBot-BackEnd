package com.financebot.transaction.application.dto.request;

import com.financebot.transaction.domain.SourceType;
import com.financebot.transaction.domain.TransactionType;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.assertj.core.api.Assertions.assertThat;

class InstallmentLimitValidationTest {
    @Test void validaLimiteNoContratoRestAntesDeEntrarNoCasoDeUso() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            for (int count : new int[]{360,361,Integer.MAX_VALUE}) {
                var request = new CreateInstallmentTransactionRequest(new BigDecimal("1000.00"), "Teste",
                        LocalDate.now(), TransactionType.EXPENSE, SourceType.WEB, 1L, 1L, count);
                assertThat(factory.getValidator().validate(request).isEmpty()).isEqualTo(count == 360);
                var existing = new CreateExistingInstallmentTransactionRequest(new BigDecimal("1000.00"), null,
                        "Teste", LocalDate.now(), TransactionType.EXPENSE, SourceType.WEB, 1L, 1L, count, count);
                assertThat(factory.getValidator().validate(existing).isEmpty()).isEqualTo(count == 360);
                var telegram = new com.financebot.telegram.dto.request.CreateInstallmentTransactionFromTelegramRequest(
                        123L, new BigDecimal("1000.00"), "Teste", LocalDate.now(),
                        "Conta", "Categoria", count);
                assertThat(factory.getValidator().validate(telegram).isEmpty()).isEqualTo(count == 360);
                var telegramExisting = new com.financebot.telegram.dto.request.CreateExistingInstallmentTransactionFromTelegramRequest(
                        123L, new BigDecimal("1000.00"), null, "Teste", LocalDate.now(),
                        "Conta", "Categoria", count, count);
                assertThat(factory.getValidator().validate(telegramExisting).isEmpty()).isEqualTo(count == 360);
            }
        }
    }
}
