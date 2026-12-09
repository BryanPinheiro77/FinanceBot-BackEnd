package com.financebot.telegrambot.media.application;

import com.financebot.telegrambot.media.application.exception.MediaExtractionException;
import com.financebot.telegrambot.media.application.port.out.DocumentTextExtractor;
import com.financebot.telegrambot.media.application.port.out.AudioTextExtractor;
import com.financebot.telegrambot.media.application.port.out.ImageTextExtractor;
import com.financebot.telegrambot.media.application.port.out.TelegramFileDownloader;
import com.financebot.telegrambot.service.TelegramCommandService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.telegram.telegrambots.meta.api.objects.Document;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.api.objects.photo.PhotoSize;

import java.io.ByteArrayInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TelegramMediaMessageHandlerTest {

    @Mock private MediaProcessingGuard guard;
    @Mock private DocumentTextExtractor extractor;
    @Mock private ImageTextExtractor imageExtractor;
    @Mock private AudioTextExtractor audioExtractor;
    @Mock private TelegramFileDownloader downloader;
    @Mock private TelegramCommandService commandService;

    private TelegramMediaMessageHandler handler;

    @BeforeEach
    void setUp() {
        handler = new TelegramMediaMessageHandler(guard, extractor, imageExtractor, audioExtractor, downloader, commandService);
        org.mockito.Mockito.lenient().when(guard.process(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenAnswer(call -> ((java.util.concurrent.Callable<String>) call.getArgument(1)).call());
    }

    @Test
    void shouldSendExtractedPdfTextToExistingCommandFlow() {
        Document document = pdfDocument();
        Message message = Message.builder().document(document).build();
        when(extractor.supports("application/pdf", "fatura.pdf")).thenReturn(true);
        when(downloader.download("file-id")).thenReturn(new ByteArrayInputStream(new byte[]{1}));
        when(extractor.extract(org.mockito.ArgumentMatchers.any())).thenReturn("gastei 50 no mercado");
        when(commandService.handleMessage("gastei 50 no mercado", 123L, "bryan", "Bryan"))
                .thenReturn("Preview");

        String response = handler.handle(message, 123L, "bryan", "Bryan");

        assertThat(response).isEqualTo("Preview");
        verify(commandService).handleMessage("gastei 50 no mercado", 123L, "bryan", "Bryan");
    }

    @Test
    void shouldRejectUnsupportedDocumentBeforeDownload() {
        Document document = new Document();
        document.setMimeType("text/plain");
        document.setFileName("nota.txt");
        Message message = Message.builder().document(document).build();
        when(extractor.supports("text/plain", "nota.txt")).thenReturn(false);

        String response = handler.handle(message, 123L, "bryan", "Bryan");

        assertThat(response).contains("apenas documentos PDF");
        verify(downloader, never()).download(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void shouldReturnFriendlyMessageWhenExtractionFails() {
        Document document = pdfDocument();
        Message message = Message.builder().document(document).build();
        when(extractor.supports("application/pdf", "fatura.pdf")).thenReturn(true);
        when(downloader.download("file-id")).thenReturn(new ByteArrayInputStream(new byte[]{1}));
        when(extractor.extract(org.mockito.ArgumentMatchers.any()))
                .thenThrow(new MediaExtractionException("invalid pdf"));

        String response = handler.handle(message, 123L, "bryan", "Bryan");

        assertThat(response).contains("Não consegui ler esse PDF");
        verify(commandService, never()).handleMessage(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any()
        );
    }

    @Test
    void shouldSendExtractedImageTextToExistingCommandFlow() {
        PhotoSize photo = PhotoSize.builder().fileId("photo-id").fileSize(100).build();
        Message message = Message.builder().photo(java.util.List.of(photo)).build();
        when(downloader.download("photo-id")).thenReturn(new ByteArrayInputStream(new byte[]{1}));
        when(imageExtractor.extract(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq("image/jpeg")))
                .thenReturn("gastei 30 na farmácia");
        when(commandService.handleMessage("gastei 30 na farmácia", 123L, "bryan", "Bryan"))
                .thenReturn("Preview");

        String response = handler.handle(message, 123L, "bryan", "Bryan");

        assertThat(response).isEqualTo("Preview");
    }

    @Test
    void shouldSendTranscribedVoiceToExistingCommandFlow() {
        var voice = org.telegram.telegrambots.meta.api.objects.Voice.builder()
                .fileId("voice-id").mimeType("audio/ogg").build();
        Message message = Message.builder().voice(voice).build();
        when(downloader.download("voice-id")).thenReturn(new ByteArrayInputStream(new byte[]{1}));
        when(audioExtractor.extract(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq("telegram-voice.ogg"),
                org.mockito.ArgumentMatchers.eq("audio/ogg"))).thenReturn("me lembre de pagar o aluguel");
        when(commandService.handleMessage("me lembre de pagar o aluguel", 123L, "bryan", "Bryan"))
                .thenReturn("Preview");

        String response = handler.handle(message, 123L, "bryan", "Bryan");

        assertThat(response).isEqualTo("Preview");
    }

    @Test
    void semAutorizacaoOuCotaNaoBaixaNemExtraiMidia() {
        org.mockito.Mockito.doReturn("Acesso negado").when(guard).process(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        assertThat(handler.handle(Message.builder().document(pdfDocument()).build(), 123L, "teste", "Teste"))
                .isEqualTo("Acesso negado");
        org.mockito.Mockito.verifyNoInteractions(downloader, extractor, imageExtractor, audioExtractor, commandService);
    }

    private Document pdfDocument() {
        Document document = new Document();
        document.setMimeType("application/pdf");
        document.setFileName("fatura.pdf");
        document.setFileId("file-id");
        return document;
    }
}
