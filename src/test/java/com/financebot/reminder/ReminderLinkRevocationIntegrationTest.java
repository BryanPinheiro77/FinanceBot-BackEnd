package com.financebot.reminder;

import com.financebot.reminder.application.command.CreateReminderCommand;
import com.financebot.reminder.application.usecase.ReminderUseCase;
import com.financebot.user.domain.User;
import com.financebot.user.dto.request.TelegramLinkConfirmRequest;
import com.financebot.user.repository.UserRepository;
import com.financebot.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:reminder_link_revocation;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
        "financebot.recurring.scheduler.cron=-", "financebot.alerts.scheduler.cron=-",
        "financebot.alerts.publish-interval=86400000", "financebot.reminders.publish-interval=86400000"
})
@ActiveProfiles("test")
@Transactional
class ReminderLinkRevocationIntegrationTest {
    @Autowired ReminderUseCase reminders;
    @Autowired UserService userService;
    @Autowired UserRepository users;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactions;

    @Test
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void perfilCarregadoAntesDaRevogacaoNaoRestauraOVinculo() throws Exception {
        User user = new User();
        user.setName("Teste"); user.setEmail("profile-race@example.test"); user.setPassword("unused");
        user.setTelegramId(123L);
        users.saveAndFlush(user);
        var loaded = new java.util.concurrent.CountDownLatch(1);
        var revoked = new java.util.concurrent.CountDownLatch(1);
        try (var executor = java.util.concurrent.Executors.newSingleThreadExecutor()) {
            var update = executor.submit(() -> new org.springframework.transaction.support.TransactionTemplate(transactions)
                    .executeWithoutResult(status -> {
                        User stale = users.findById(user.getId()).orElseThrow();
                        loaded.countDown();
                        try {
                            if (!revoked.await(30, java.util.concurrent.TimeUnit.SECONDS)) throw new IllegalStateException("timeout");
                        } catch (InterruptedException exception) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException(exception);
                        }
                        stale.setMonthlyBaseIncome(new java.math.BigDecimal("100.00"));
                        users.saveAndFlush(stale);
                    }));
            assertThat(loaded.await(30, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
            try {
                userService.disconnectTelegram(new UsernamePasswordAuthenticationToken(user.getEmail(), "unused"));
            } finally { revoked.countDown(); }
            update.get(30, java.util.concurrent.TimeUnit.SECONDS);
            User current = users.findById(user.getId()).orElseThrow();
            assertThat(current.getTelegramId()).isNull();
            assertThat(current.getTelegramLinkVersion()).isEqualTo(1L);
            assertThat(current.getMonthlyBaseIncome()).isEqualByComparingTo("100.00");
        } finally {
            revoked.countDown();
            users.deleteById(user.getId());
        }
    }

    @Test void trocaDeDestinoInvalidaEventoERecarregaConteudoAtual() {
        User user = new User();
        user.setName("Teste"); user.setEmail("reminder-destination@example.test"); user.setPassword("unused");
        user.setTelegramId(123L);
        users.saveAndFlush(user);
        var reminder = reminders.create(new CreateReminderCommand("Antigo", LocalDate.now(), 0, null, user.getId()));
        var event = reminders.claimPending(LocalDate.now()).getFirst();

        user.setTelegramLinkCode("FIN-SWAP12");
        user.setTelegramLinkCodeExpiresAt(LocalDateTime.now().plusMinutes(5));
        users.saveAndFlush(user);
        userService.confirmTelegramLink(new TelegramLinkConfirmRequest("FIN-SWAP12", 456L, null));
        assertThat(reminders.authorizeDelivery(reminder.getId(), event.getReminderDate(), 123L, event.getTelegramLinkVersion()))
                .isEmpty();

        reminders.update(reminder.getId(), new com.financebot.reminder.application.command.UpdateReminderCommand(
                "Conteúdo atual", event.getReminderDate(), 0, true, user.getId()));
        reminders.releaseClaim(reminder.getId());
        var current = reminders.claimPending(LocalDate.now()).getFirst();
        assertThat(reminders.authorizeDelivery(current.getId(), current.getReminderDate(), 456L, current.getTelegramLinkVersion()))
                .hasValueSatisfying(authorized -> assertThat(authorized.getDescription()).isEqualTo("Conteúdo atual"));
    }

    @Test void eventoEnfileiradoAntesDeDesvincularNaoReviveAoConectarMesmoTelegram() {
        User user = new User();
        user.setName("Teste"); user.setEmail("reminder-link@example.test"); user.setPassword("unused");
        user.setTelegramId(123L);
        users.saveAndFlush(user);
        var reminder = reminders.create(new CreateReminderCommand("Conteúdo privado", LocalDate.now(), 0, null, user.getId()));
        var event = reminders.claimPending(LocalDate.now()).getFirst();
        assertThat(reminders.authorizeDelivery(reminder.getId(), event.getReminderDate(), 123L, event.getTelegramLinkVersion()))
                .isPresent();
        userService.disconnectTelegram(new UsernamePasswordAuthenticationToken(user.getEmail(), "unused"));
        assertThat(reminders.authorizeDelivery(reminder.getId(), event.getReminderDate(), 123L, event.getTelegramLinkVersion()))
                .isEmpty();
        user.setTelegramLinkCode("FIN-TEST12");
        user.setTelegramLinkCodeExpiresAt(LocalDateTime.now().plusMinutes(5));
        users.saveAndFlush(user);
        userService.confirmTelegramLink(new TelegramLinkConfirmRequest("FIN-TEST12",123L,null));
        assertThat(reminders.authorizeDelivery(reminder.getId(), event.getReminderDate(), 123L, event.getTelegramLinkVersion()))
                .isEmpty();
        reminders.releaseClaim(reminder.getId());
        var current = reminders.claimPending(LocalDate.now()).getFirst();
        assertThat(current.getTelegramLinkVersion()).isGreaterThan(event.getTelegramLinkVersion());
        assertThat(reminders.authorizeDelivery(reminder.getId(), current.getReminderDate(),123L,current.getTelegramLinkVersion()))
                .isPresent();
    }
}
