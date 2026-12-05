package com.financeiro.whatsapp.parser;

public record UnrecognizedMessage(String reason) implements ParsedMessage {

    @Override
    public MessageIntent intent() {
        return MessageIntent.UNKNOWN;
    }
}
