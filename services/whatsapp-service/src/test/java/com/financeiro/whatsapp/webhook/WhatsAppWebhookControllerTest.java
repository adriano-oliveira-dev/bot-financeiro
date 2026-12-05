package com.financeiro.whatsapp.webhook;

import com.financeiro.whatsapp.client.WhatsAppGraphApiClient;
import com.financeiro.whatsapp.messaging.ExpenseManagementConversation;
import com.financeiro.whatsapp.messaging.MessageProcessingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(WhatsAppWebhookController.class)
@Import({WhatsAppWebhookPayloadParser.class, WhatsAppWebhookMessageExtractor.class})
@ExtendWith(OutputCaptureExtension.class)
class WhatsAppWebhookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WebhookVerificationService verificationService;

    @MockitoBean
    private WebhookSignatureVerifier signatureVerifier;

    @MockitoBean
    private MessageProcessingService messageProcessingService;

    @MockitoBean
    private ExpenseManagementConversation management;

    @MockitoBean
    private WhatsAppGraphApiClient whatsAppGraphApiClient;

    @Test
    void shouldReturnChallengeWhenVerificationIsValid() throws Exception {
        when(verificationService.isValid("subscribe", "verify-secret"))
                .thenReturn(true);

        mockMvc.perform(get("/webhooks/whatsapp")
                        .queryParam("hub.mode", "subscribe")
                        .queryParam("hub.verify_token", "verify-secret")
                        .queryParam("hub.challenge", "challenge-123"))
                .andExpect(status().isOk())
                .andExpect(content().string("challenge-123"));
    }

    @Test
    void shouldRejectInvalidVerification() throws Exception {
        when(verificationService.isValid(any(), any())).thenReturn(false);

        mockMvc.perform(get("/webhooks/whatsapp")
                        .queryParam("hub.mode", "subscribe")
                        .queryParam("hub.verify_token", "wrong-secret")
                        .queryParam("hub.challenge", "challenge-123"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldProcessTextMessageAndLogDeliveryStatusFromSamePayload(CapturedOutput output) throws Exception {
        when(signatureVerifier.isValid(any(), any(byte[].class))).thenReturn(true);
        when(messageProcessingService.process(
                "5511999999999",
                "wamid-001",
                "gastei 49,90 com feira"
        )).thenReturn("Gasto registrado: R$ 49,90 em Feira.");

        String payload = """
                {
                  "object": "whatsapp_business_account",
                  "entry": [
                    {
                      "id": "business-account-id",
                      "changes": [
                        {
                          "field": "messages",
                          "value": {
                            "messaging_product": "whatsapp",
                            "statuses": [{"id": "wamid.previous-reply", "status": "delivered"}],
                            "messages": [
                              {
                                "from": "5511999999999",
                                "id": "wamid-001",
                                "timestamp": "1789830000",
                                "type": "text",
                                "text": { "body": "gastei 49,90 com feira" }
                              }
                            ]
                          }
                        }
                      ]
                    }
                  ]
                }
                """;

        mockMvc.perform(post("/webhooks/whatsapp")
                        .header("X-Hub-Signature-256", "sha256=valid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());

        verify(messageProcessingService).process(
                "5511999999999",
                "wamid-001",
                "gastei 49,90 com feira"
        );
        verify(whatsAppGraphApiClient).sendTextMessage(
                "5511999999999",
                "Gasto registrado: R$ 49,90 em Feira."
        );
        assertThat(output).contains("messageId=wamid.previous-reply, status=delivered");
    }

    @Test
    void shouldLogFailedDeliveryWithoutReprocessingOrLoggingRecipient(CapturedOutput output) throws Exception {
        when(signatureVerifier.isValid(any(), any(byte[].class))).thenReturn(true);
        String payload = """
                {
                  "object": "whatsapp_business_account",
                  "entry": [{
                    "changes": [{
                      "field": "messages",
                      "value": {
                        "statuses": [
                          null,
                          {"status": "failed"},
                          {
                            "id": "wamid.failed-reply",
                            "status": "failed",
                            "recipient_id": "551188887777",
                            "errors": [
                              {"code": 130497, "title": "Restricao aplicada pela Meta"},
                              null,
                              {"title": "Erro sem codigo"}
                            ]
                          },
                          {"id": "wamid.no-error-detail", "status": "failed"}
                        ]
                      }
                    }]
                  }]
                }
                """;

        mockMvc.perform(post("/webhooks/whatsapp")
                        .header("X-Hub-Signature-256", "sha256=valid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());

        verifyNoInteractions(messageProcessingService, whatsAppGraphApiClient);
        assertThat(output)
                .contains("messageId=wamid.failed-reply, status=failed, errorCodes=[130497]")
                .contains("messageId=wamid.no-error-detail, status=failed, errorCodes=[]")
                .doesNotContain("messageId=null", "551188887777", "Restricao aplicada pela Meta");
    }

    @Test
    void shouldRejectWebhookWithInvalidSignatureBeforeParsing() throws Exception {
        when(signatureVerifier.isValid(any(), any(byte[].class))).thenReturn(false);

        mockMvc.perform(post("/webhooks/whatsapp")
                        .header("X-Hub-Signature-256", "sha256=invalid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectMalformedSignedPayload() throws Exception {
        when(signatureVerifier.isValid(any(), any(byte[].class))).thenReturn(true);

        mockMvc.perform(post("/webhooks/whatsapp")
                        .header("X-Hub-Signature-256", "sha256=valid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("not-json"))
                .andExpect(status().isBadRequest());
    }
}
