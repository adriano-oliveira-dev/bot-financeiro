package com.financeiro.whatsapp.webhook;

public record IncomingTextMessage(
        String userId,
        String whatsappMessageId,
        String text
) implements IncomingMessage {
}
