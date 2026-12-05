package com.financeiro.whatsapp.webhook;

record IncomingActionMessage(String userId, String whatsappMessageId, String actionId) implements IncomingMessage {}
