package com.financeiro.whatsapp.webhook;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record WhatsAppWebhookPayload(List<Entry> entry) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Entry(List<Change> changes) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Change(String field, Value value) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Value(List<Message> messages, List<DeliveryStatus> statuses) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record DeliveryStatus(String id, String status, List<DeliveryError> errors) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record DeliveryError(Integer code) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Message(
            String id,
            String from,
            String type,
            Text text,
            Interactive interactive
    ) {
        public Message(String id, String from, String type, Text text) {
            this(id, from, type, text, null);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Interactive(
            String type,
            @com.fasterxml.jackson.annotation.JsonProperty("list_reply") Reply listReply,
            @com.fasterxml.jackson.annotation.JsonProperty("button_reply") Reply buttonReply
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Reply(String id) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Text(String body) {
    }
}
