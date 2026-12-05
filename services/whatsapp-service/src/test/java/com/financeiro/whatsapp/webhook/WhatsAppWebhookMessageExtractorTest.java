package com.financeiro.whatsapp.webhook;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WhatsAppWebhookMessageExtractorTest {

    private final WhatsAppWebhookMessageExtractor extractor =
            new WhatsAppWebhookMessageExtractor();

    @Test
    void shouldExtractOnlyValidTextMessages() {
        WhatsAppWebhookPayload.Message validMessage = message(
                "wamid-001", "5511999999999", "text", " gastei 10 com feira "
        );
        WhatsAppWebhookPayload.Message imageMessage = message(
                "wamid-002", "5511999999999", "image", null
        );
        WhatsAppWebhookPayload.Message incompleteMessage = message(
                null, "5511999999999", "text", "gastei 20 com roupa"
        );
        WhatsAppWebhookPayload payload = payload(
                new WhatsAppWebhookPayload.Change(
                        "messages",
                        new WhatsAppWebhookPayload.Value(List.of(
                                validMessage,
                                imageMessage,
                                incompleteMessage,
                                validMessage
                        ), null)
                ),
                new WhatsAppWebhookPayload.Change("statuses", null)
        );

        List<IncomingTextMessage> messages = extractor.extract(payload);

        assertThat(messages).containsExactly(new IncomingTextMessage(
                "5511999999999",
                "wamid-001",
                "gastei 10 com feira"
        ));
    }

    @Test
    void shouldSafelyIgnorePayloadWithoutMessages() {
        assertThat(extractor.extract(null)).isEmpty();
        assertThat(extractor.extract(new WhatsAppWebhookPayload(null))).isEmpty();
        assertThat(extractor.extract(payload(
                new WhatsAppWebhookPayload.Change("messages", null)
        ))).isEmpty();
    }

    private WhatsAppWebhookPayload payload(WhatsAppWebhookPayload.Change... changes) {
        return new WhatsAppWebhookPayload(List.of(
                new WhatsAppWebhookPayload.Entry(List.of(changes))
        ));
    }

    private WhatsAppWebhookPayload.Message message(
            String id,
            String from,
            String type,
            String body
    ) {
        return new WhatsAppWebhookPayload.Message(
                id,
                from,
                type,
                body == null ? null : new WhatsAppWebhookPayload.Text(body)
        );
    }
}
