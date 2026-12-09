package com.financebot.telegrambot.media.application;

import com.financebot.telegrambot.media.application.exception.MediaExtractionException;
import com.financebot.telegrambot.media.application.port.out.DocumentTextExtractor;
import com.financebot.telegrambot.media.application.port.out.AudioTextExtractor;
import com.financebot.telegrambot.media.application.port.out.ImageTextExtractor;
import com.financebot.telegrambot.media.application.port.out.TelegramFileDownloader;
import com.financebot.telegrambot.service.TelegramCommandService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.Document;
import org.telegram.telegrambots.meta.api.objects.photo.PhotoSize;
import org.telegram.telegrambots.meta.api.objects.message.Message;

import java.io.InputStream;

@Component
@RequiredArgsConstructor
public class TelegramMediaMessageHandler {

    private final MediaProcessingGuard processingGuard;
    private final DocumentTextExtractor documentTextExtractor;
    private final ImageTextExtractor imageTextExtractor;
    private final AudioTextExtractor audioTextExtractor;
    private final TelegramFileDownloader telegramFileDownloader;
    private final TelegramCommandService telegramCommandService;

    public String handle(
            Message message,
            Long telegramId,
            String telegramUsername,
            String telegramFirstName
    ) {
        if (message == null) {
            return unsupportedMediaMessage();
        }
        return processingGuard.process(telegramId,
                () -> handleAuthorized(message, telegramId, telegramUsername, telegramFirstName));
    }

    private String handleAuthorized(Message message, Long telegramId, String telegramUsername, String telegramFirstName) {

        Document document = message.getDocument();
        if (document == null && message.hasPhoto()) {
            return handlePhoto(message, telegramId, telegramUsername, telegramFirstName);
        }
        if (document == null && (message.hasVoice() || message.hasAudio())) {
            return handleAudio(message, telegramId, telegramUsername, telegramFirstName);
        }
        if (document == null) {
            return "Por enquanto consigo processar documentos PDF, imagens e áudios.";
        }

        if (!documentTextExtractor.supports(document.getMimeType(), document.getFileName())) {
            return "Por enquanto consigo processar apenas documentos PDF. Imagens e áudios serão adicionados em breve.";
        }

        try (InputStream content = telegramFileDownloader.download(document.getFileId())) {
            String extractedText = documentTextExtractor.extract(content);
            return routeExtractedText(
                    extractedText,
                    telegramId,
                    telegramUsername,
                    telegramFirstName
            );
        } catch (MediaExtractionException exception) {
            return "Não consegui ler esse PDF. Envie um arquivo PDF válido com texto e tente novamente.";
        } catch (Exception exception) {
            return "Não consegui processar esse arquivo agora. Tente novamente em alguns instantes.";
        }
    }

    private String routeExtractedText(String text, Long telegramId, String username, String firstName) {
        if (Thread.currentThread().isInterrupted()) throw new MediaExtractionException("Processamento cancelado");
        return telegramCommandService.handleMessage(text, telegramId, username, firstName);
    }

    private String unsupportedMediaMessage() {
        return "Por enquanto consigo processar documentos PDF, imagens e áudios.";
    }

    private String handlePhoto(
            Message message,
            Long telegramId,
            String telegramUsername,
            String telegramFirstName
    ) {
        PhotoSize photo = message.getPhoto().stream()
                .max(java.util.Comparator.comparing(PhotoSize::getFileSize,
                        java.util.Comparator.nullsFirst(Integer::compareTo)))
                .orElse(null);
        if (photo == null) {
            return "Não consegui identificar a imagem enviada.";
        }

        try (InputStream content = telegramFileDownloader.download(photo.getFileId())) {
            String extractedText = imageTextExtractor.extract(content, "image/jpeg");
            return routeExtractedText(
                    extractedText,
                    telegramId,
                    telegramUsername,
                    telegramFirstName
            );
        } catch (MediaExtractionException exception) {
            return "Não consegui ler o texto dessa imagem. Verifique se ela está nítida e tente novamente.";
        } catch (Exception exception) {
            return "Não consegui processar essa imagem agora. Tente novamente em alguns instantes.";
        }
    }

    private String handleAudio(
            Message message,
            Long telegramId,
            String telegramUsername,
            String telegramFirstName
    ) {
        String fileId;
        String fileName;
        String contentType;
        if (message.hasVoice()) {
            fileId = message.getVoice().getFileId();
            fileName = "telegram-voice.ogg";
            contentType = message.getVoice().getMimeType();
        } else {
            fileId = message.getAudio().getFileId();
            fileName = message.getAudio().getFileName();
            contentType = message.getAudio().getMimeType();
        }

        try (InputStream content = telegramFileDownloader.download(fileId)) {
            String extractedText = audioTextExtractor.extract(content, fileName, contentType);
            return routeExtractedText(
                    extractedText,
                    telegramId,
                    telegramUsername,
                    telegramFirstName
            );
        } catch (MediaExtractionException exception) {
            return "Não consegui transcrever esse áudio. Tente enviar uma gravação mais nítida.";
        } catch (Exception exception) {
            return "Não consegui processar esse áudio agora. Tente novamente em alguns instantes.";
        }
    }
}
