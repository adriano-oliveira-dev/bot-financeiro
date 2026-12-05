package com.financeiro.whatsapp.webhook;

import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.util.Optional;

@Component
public class WhatsAppWebhookPayloadParser {

    private final JsonMapper jsonMapper;

    public WhatsAppWebhookPayloadParser(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public Optional<WhatsAppWebhookPayload> parse(byte[] rawBody) {
        if (rawBody == null || rawBody.length == 0) {
            return Optional.empty();
        }

        try {
            return Optional.of(
                    jsonMapper.readValue(rawBody, WhatsAppWebhookPayload.class)
            );
        } catch (JacksonException exception) {
            return Optional.empty();
        }
    }
}
