package com.financeiro.whatsapp.client;

import com.financeiro.whatsapp.exception.WhatsAppGraphApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

@ExtendWith(OutputCaptureExtension.class)
class WhatsAppGraphApiClientTest {

    private MockRestServiceServer server;
    private WhatsAppGraphApiClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("https://graph.facebook.test");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new WhatsAppGraphApiClient(
                builder.build(),
                "v99.0",
                "phone-number-id",
                "access-token"
        );
    }

    @Test
    void shouldSendTextMessageThroughGraphApi(CapturedOutput output) {
        server.expect(once(), requestTo(
                        "https://graph.facebook.test/v99.0/phone-number-id/messages"
                ))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer access-token"))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {
                          "messaging_product": "whatsapp",
                          "recipient_type": "individual",
                          "to": "5511999999999",
                          "type": "text",
                          "text": {
                            "preview_url": false,
                            "body": "Gasto registrado: R$ 49,90 em Feira."
                          }
                        }
                        """))
                .andRespond(withSuccess("""
                        {
                          "messaging_product": "whatsapp",
                          "contacts": [{"input": "5511999999999", "wa_id": "5511999999999"}],
                          "messages": [{"id": "wamid.response-001"}]
                        }
                        """, MediaType.APPLICATION_JSON));

        client.sendTextMessage(
                "5511999999999",
                "Gasto registrado: R$ 49,90 em Feira."
        );

        server.verify();
        assertThat(output).contains("Envio aceito pela API do WhatsApp: messageId=wamid.response-001");
    }

    @Test
    void shouldSplitLongResponsesAtALineBreak() {
        String first = "a".repeat(4000);
        String second = "b".repeat(150);
        String url = "https://graph.facebook.test/v99.0/phone-number-id/messages";
        for (String body : new String[]{first, second}) {
            server.expect(once(), requestTo(url))
                    .andExpect(method(HttpMethod.POST))
                    .andExpect(content().json("{\"text\":{\"body\":\"" + body + "\"}}"))
                    .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        }

        client.sendTextMessage("5511999999999", first + "\n" + second);

        server.verify();
    }

    @Test
    void shouldWrapGraphApiHttpFailure() {
        server.expect(once(), requestTo(
                        "https://graph.facebook.test/v99.0/phone-number-id/messages"
                ))
                .andRespond(withUnauthorizedRequest());

        assertThatThrownBy(() -> client.sendTextMessage(
                "5511999999999",
                "Resposta"
        )).isInstanceOf(WhatsAppGraphApiException.class)
                .hasMessage("Nao foi possivel enviar a resposta pela WhatsApp Graph API.");

        server.verify();
    }

    @Test
    void shouldRejectMissingConfigurationBeforeCallingGraphApi() {
        WhatsAppGraphApiClient unconfiguredClient = new WhatsAppGraphApiClient(
                RestClient.create("https://graph.facebook.test"),
                "",
                "",
                ""
        );

        assertThatThrownBy(() -> unconfiguredClient.sendTextMessage(
                "5511999999999",
                "Resposta"
        )).isInstanceOf(WhatsAppGraphApiException.class)
                .hasMessageContaining("WHATSAPP_GRAPH_API_VERSION");
    }
}
