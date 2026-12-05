package com.financeiro.whatsapp.webhook;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class WhatsAppWebhookPayloadParserTest {

    private final WhatsAppWebhookPayloadParser parser =
            new WhatsAppWebhookPayloadParser(JsonMapper.builder().build());

    @Test
    void shouldParseRealisticPayloadAndIgnoreUnknownFields() {
        byte[] rawBody = """
                {
                  "object": "whatsapp_business_account",
                  "entry": [{
                    "id": "business-id",
                    "changes": [{
                      "field": "messages",
                      "value": {
                        "messaging_product": "whatsapp",
                        "messages": [{
                          "from": "5511999999999",
                          "id": "wamid-001",
                          "timestamp": "1789830000",
                          "type": "text",
                          "text": {"body": "gastei 10 com feira"}
                        }]
                      }
                    }]
                  }]
                }
                """.getBytes(StandardCharsets.UTF_8);

        WhatsAppWebhookPayload payload = parser.parse(rawBody).orElseThrow();

        WhatsAppWebhookPayload.Message message = payload.entry().getFirst()
                .changes().getFirst()
                .value().messages().getFirst();
        assertThat(message.id()).isEqualTo("wamid-001");
        assertThat(message.text().body()).isEqualTo("gastei 10 com feira");
    }

    @Test
    void shouldReturnEmptyForMalformedOrEmptyBody() {
        assertThat(parser.parse(new byte[0])).isEmpty();
        assertThat(parser.parse("not-json".getBytes(StandardCharsets.UTF_8))).isEmpty();
    }
}
