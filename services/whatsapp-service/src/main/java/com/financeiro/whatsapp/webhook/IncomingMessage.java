package com.financeiro.whatsapp.webhook;

sealed interface IncomingMessage permits IncomingTextMessage, IncomingActionMessage {
    String userId();
    String whatsappMessageId();
}
