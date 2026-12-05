package com.financeiro.whatsapp.client;

import com.financeiro.whatsapp.exception.WhatsAppGraphApiException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

@Component
public class WhatsAppGraphApiClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhatsAppGraphApiClient.class);
    private static final int MAX_TEXT_LENGTH = 4096;

    private final RestClient restClient;
    private final String apiVersion;
    private final String phoneNumberId;
    private final String accessToken;

    public WhatsAppGraphApiClient(
            @Qualifier("whatsAppGraphRestClient") RestClient restClient,
            @Value("${whatsapp.graph-api.version}") String apiVersion,
            @Value("${whatsapp.graph-api.phone-number-id}") String phoneNumberId,
            @Value("${whatsapp.graph-api.access-token}") String accessToken
    ) {
        this.restClient = restClient;
        this.apiVersion = apiVersion;
        this.phoneNumberId = phoneNumberId;
        this.accessToken = accessToken;
    }

    public void sendTextMessage(String recipient, String message) {
        requireConfigured(apiVersion, "WHATSAPP_GRAPH_API_VERSION");
        requireConfigured(phoneNumberId, "WHATSAPP_PHONE_NUMBER_ID");
        requireConfigured(accessToken, "WHATSAPP_ACCESS_TOKEN");
        requireText(recipient, "recipient");
        requireText(message, "message");

        String text = message.trim();
        while (text.length() > MAX_TEXT_LENGTH) {
            int end = text.lastIndexOf('\n', MAX_TEXT_LENGTH);
            if (end <= 0) {
                end = Character.isHighSurrogate(text.charAt(MAX_TEXT_LENGTH - 1))
                        ? MAX_TEXT_LENGTH - 1 : MAX_TEXT_LENGTH;
            }
            sendTextChunk(recipient, text.substring(0, end));
            text = text.substring(end).trim();
        }
        if (!text.isEmpty()) {
            sendTextChunk(recipient, text);
        }
    }

    public void sendList(String recipient, String text, List<ListRow> rows) {
        var action = Map.of("button", "Selecionar gasto",
                "sections", List.of(Map.of("title", "Gastos", "rows", rows)));
        sendInteractive(recipient, "list", text, action);
    }

    public void sendButtons(String recipient, String text, String confirmId, String confirmLabel, String cancelId) {
        var cancel = Map.of("type", "reply", "reply", Map.of("id", cancelId, "title", "Cancelar"));
        var buttons = confirmId == null ? List.of(cancel) : List.of(
                Map.of("type", "reply", "reply", Map.of("id", confirmId, "title", confirmLabel)), cancel
        );
        sendInteractive(recipient, "button", text, Map.of("buttons", buttons));
    }

    private void sendInteractive(String recipient, String type, String text, Map<String, ?> action) {
        requireConfigured(apiVersion, "WHATSAPP_GRAPH_API_VERSION");
        requireConfigured(phoneNumberId, "WHATSAPP_PHONE_NUMBER_ID");
        requireConfigured(accessToken, "WHATSAPP_ACCESS_TOKEN");
        requireText(recipient, "recipient");
        var interactive = Map.of("type", type, "body", Map.of("text", text), "action", action);
        sendPayload(Map.of("messaging_product", "whatsapp", "recipient_type", "individual",
                "to", recipient, "type", "interactive", "interactive", interactive));
    }

    public record ListRow(String id, String title, String description) {}

    private void sendTextChunk(String recipient, String message) {
        sendPayload(SendTextMessageRequest.create(recipient.trim(), message.trim()));
    }

    private void sendPayload(Object body) {
        try {
            SendTextMessageResponse response = restClient.post()
                    .uri(uriBuilder -> uriBuilder
                            .pathSegment(apiVersion.trim(), phoneNumberId.trim(), "messages")
                            .build())
                    .headers(headers -> headers.setBearerAuth(accessToken.trim()))
                    .body(body)
                    .retrieve()
                    .body(SendTextMessageResponse.class);
            logAcceptedMessage(response);
        } catch (RestClientException exception) {
            throw new WhatsAppGraphApiException(
                    "Nao foi possivel enviar a resposta pela WhatsApp Graph API.",
                    exception
            );
        }
    }

    private void logAcceptedMessage(SendTextMessageResponse response) {
        if (response == null || response.messages() == null) {
            return;
        }

        for (SentMessage message : response.messages()) {
            if (message != null && message.id() != null && !message.id().isBlank()) {
                LOGGER.info("Envio aceito pela API do WhatsApp: messageId={}", message.id());
            }
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SendTextMessageResponse(List<SentMessage> messages) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SentMessage(String id) {
    }

    private void requireConfigured(String value, String environmentVariable) {
        if (value == null || value.isBlank()) {
            throw new WhatsAppGraphApiException(
                    "Configuracao obrigatoria ausente: " + environmentVariable
            );
        }
    }

    private void requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
    }
}
