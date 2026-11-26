package com.financebot.telegrambot.bot;

import com.financebot.telegrambot.config.TelegramBotProperties;
import com.financebot.telegrambot.observability.FinanceBotMetrics;
import com.financebot.telegrambot.media.application.TelegramMediaMessageHandler;
import com.financebot.telegrambot.service.TelegramCommandService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.chat.Chat;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class FinanceTelegramBotTest {
    @Mock private TelegramCommandService commandService;
    @Mock private TelegramClient telegramClient;
    @Mock private FinanceBotMetrics metrics;
    @Mock private TelegramMediaMessageHandler mediaMessageHandler;

    private FinanceTelegramBot bot;

    @BeforeEach
    void setUp() {
        bot = new FinanceTelegramBot(
                new TelegramBotProperties("token", "financebot"),
                commandService,
                telegramClient,
                metrics,
                mediaMessageHandler
        );
    }

    @Test
    void recordsSuccessfulMessageDelivery() throws Exception {
        Update update = textUpdate();
        when(commandService.handleMessage("gastei 20", 123L, "bryan", "Bryan"))
                .thenReturn("Preview");

        bot.consume(List.of(update));

        verify(telegramClient).execute(any(SendMessage.class));
        verify(metrics).recordTelegramMessage("success");
    }

    @Test
    void recordsDeliveryFailure() throws Exception {
        Update update = textUpdate();
        when(commandService.handleMessage("gastei 20", 123L, "bryan", "Bryan"))
                .thenReturn("Preview");
        doThrow(new IllegalStateException("telegram unavailable"))
                .when(telegramClient).execute(any(SendMessage.class));

        bot.consume(List.of(update));

        verify(metrics).recordTelegramMessage("delivery_failure");
    }

    @ParameterizedTest
    @ValueSource(strings = {"group", "supergroup", "channel"})
    void rejeitaMembrosDistintosDoMesmoChatNaoPrivado(String type) {
        Update first = textUpdate();
        first.getMessage().setChat(new Chat(-100L, type));
        first.getMessage().setText("/conectar FIN-ABC123");
        Update second = textUpdate();
        second.getMessage().setChat(new Chat(-100L, type));
        second.getMessage().setFrom(new User(456L, "Outro", false));
        second.getMessage().setText("/me");

        bot.consume(List.of(first, second));

        verifyNoInteractions(commandService, mediaMessageHandler, telegramClient);
    }

    @Test
    void rejeitaRemetenteAusenteBotOuIncoerente() {
        Update missing = textUpdate();
        missing.getMessage().setFrom(null);
        Update robot = textUpdate();
        robot.getMessage().getFrom().setIsBot(true);
        Update mismatch = textUpdate();
        mismatch.getMessage().getFrom().setId(456L);
        Update senderChat = textUpdate();
        senderChat.getMessage().setSenderChat(new Chat(-100L, "channel"));

        bot.consume(List.of(missing, robot, mismatch, senderChat));

        verifyNoInteractions(commandService, mediaMessageHandler, telegramClient);
    }

    @Test
    void rejeitaMidiaDeGrupoAntesDoProcessamento() {
        Update update = textUpdate();
        update.getMessage().setChat(new Chat(-100L, "group"));
        update.getMessage().setText(null);
        update.getMessage().setVoice(new org.telegram.telegrambots.meta.api.objects.Voice());

        bot.consume(List.of(update));

        verifyNoInteractions(commandService, mediaMessageHandler, telegramClient);
    }

    private Update textUpdate() {
        User user = new User(123L, "Bryan", false);
        user.setUserName("bryan");
        Message message = Message.builder()
                .chat(new Chat(123L, "private"))
                .from(user)
                .text("gastei 20")
                .build();
        Update update = new Update();
        update.setMessage(message);
        return update;
    }
}
