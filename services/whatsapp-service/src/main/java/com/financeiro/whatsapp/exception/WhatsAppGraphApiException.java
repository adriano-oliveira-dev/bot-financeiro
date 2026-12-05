package com.financeiro.whatsapp.exception;

public class WhatsAppGraphApiException extends RuntimeException {

    public WhatsAppGraphApiException(String message) {
        super(message);
    }

    public WhatsAppGraphApiException(String message, Throwable cause) {
        super(message, cause);
    }
}
