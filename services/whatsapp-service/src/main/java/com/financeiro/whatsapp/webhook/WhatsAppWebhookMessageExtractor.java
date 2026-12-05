package com.financeiro.whatsapp.webhook;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

@Component
public class WhatsAppWebhookMessageExtractor {

    public List<IncomingTextMessage> extract(WhatsAppWebhookPayload payload) {
        return extractMessages(payload).stream()
                .filter(IncomingTextMessage.class::isInstance).map(IncomingTextMessage.class::cast).toList();
    }

    List<IncomingMessage> extractMessages(WhatsAppWebhookPayload payload) {
        return messageValues(payload)
                .flatMap(value -> stream(value.messages()))
                .filter(Objects::nonNull)
                .filter(message -> hasText(message.id()) && hasText(message.from()))
                .map(this::incomingMessage)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    private IncomingMessage incomingMessage(WhatsAppWebhookPayload.Message message) {
        if (isValidTextMessage(message)) {
            return new IncomingTextMessage(message.from().trim(), message.id().trim(), message.text().body().trim());
        }
        if (!"interactive".equals(message.type()) || message.interactive() == null) {
            return null;
        }
        var interactive = message.interactive();
        var reply = switch (interactive.type()) {
            case "list_reply" -> interactive.listReply();
            case "button_reply" -> interactive.buttonReply();
            case null, default -> null;
        };
        return reply != null && hasText(reply.id()) && reply.id().startsWith("expense.")
                ? new IncomingActionMessage(message.from().trim(), message.id().trim(), reply.id()) : null;
    }

    public List<WhatsAppWebhookPayload.DeliveryStatus> extractDeliveryStatuses(
            WhatsAppWebhookPayload payload
    ) {
        return messageValues(payload)
                .flatMap(value -> stream(value.statuses()))
                .filter(Objects::nonNull)
                .filter(status -> hasText(status.id()) && hasText(status.status()))
                .toList();
    }

    private Stream<WhatsAppWebhookPayload.Value> messageValues(WhatsAppWebhookPayload payload) {
        if (payload == null) {
            return Stream.empty();
        }

        return stream(payload.entry())
                .filter(Objects::nonNull)
                .flatMap(entry -> stream(entry.changes()))
                .filter(Objects::nonNull)
                .filter(change -> "messages".equals(change.field()))
                .map(WhatsAppWebhookPayload.Change::value)
                .filter(Objects::nonNull);
    }

    private boolean isValidTextMessage(WhatsAppWebhookPayload.Message message) {
        return message != null
                && "text".equals(message.type())
                && hasText(message.id())
                && hasText(message.from())
                && message.text() != null
                && hasText(message.text().body());
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private <T> Stream<T> stream(List<T> values) {
        return values == null ? Stream.empty() : values.stream();
    }
}
