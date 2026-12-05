package com.financeiro.whatsapp.webhook;

import com.financeiro.whatsapp.client.WhatsAppGraphApiClient;
import com.financeiro.whatsapp.messaging.ExpenseManagementConversation;
import com.financeiro.whatsapp.messaging.MessageProcessingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/webhooks/whatsapp")
public class WhatsAppWebhookController {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhatsAppWebhookController.class);

    private final WebhookVerificationService verificationService;
    private final WebhookSignatureVerifier signatureVerifier;
    private final WhatsAppWebhookPayloadParser payloadParser;
    private final WhatsAppWebhookMessageExtractor messageExtractor;
    private final MessageProcessingService messageProcessingService;
    private final ExpenseManagementConversation management;
    private final WhatsAppGraphApiClient whatsAppGraphApiClient;

    public WhatsAppWebhookController(
            WebhookVerificationService verificationService,
            WebhookSignatureVerifier signatureVerifier,
            WhatsAppWebhookPayloadParser payloadParser,
            WhatsAppWebhookMessageExtractor messageExtractor,
            MessageProcessingService messageProcessingService,
            ExpenseManagementConversation management,
            WhatsAppGraphApiClient whatsAppGraphApiClient
    ) {
        this.verificationService = verificationService;
        this.signatureVerifier = signatureVerifier;
        this.payloadParser = payloadParser;
        this.messageExtractor = messageExtractor;
        this.messageProcessingService = messageProcessingService;
        this.management = management;
        this.whatsAppGraphApiClient = whatsAppGraphApiClient;
    }

    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> verify(
            @RequestParam(name = "hub.mode", required = false) String mode,
            @RequestParam(name = "hub.verify_token", required = false) String token,
            @RequestParam(name = "hub.challenge", required = false) String challenge
    ) {
        if (challenge != null && verificationService.isValid(mode, token)) {
            return ResponseEntity.ok(challenge);
        }
        return ResponseEntity.status(403).build();
    }

    @PostMapping
    public ResponseEntity<Void> receive(
            @RequestHeader(name = "X-Hub-Signature-256", required = false) String signature,
            @RequestBody byte[] rawBody
    ) {
        if (!signatureVerifier.isValid(signature, rawBody)) {
            return ResponseEntity.status(401).build();
        }

        WhatsAppWebhookPayload payload = payloadParser.parse(rawBody).orElse(null);
        if (payload == null) {
            return ResponseEntity.badRequest().build();
        }

        messageExtractor.extractDeliveryStatuses(payload).forEach(this::logDeliveryStatus);
        messageExtractor.extractMessages(payload).forEach(message -> {
            switch (message) {
                case IncomingActionMessage action -> management.handleAction(action.userId(), action.actionId());
                case IncomingTextMessage text -> {
                    if (!management.handleText(text.userId(), text.text())) {
                        String reply = messageProcessingService.process(text.userId(), text.whatsappMessageId(), text.text());
                        whatsAppGraphApiClient.sendTextMessage(text.userId(), reply);
                    }
                }
            }
        });
        return ResponseEntity.ok().build();
    }

    private void logDeliveryStatus(WhatsAppWebhookPayload.DeliveryStatus status) {
        if ("failed".equals(status.status())) {
            List<Integer> errorCodes = status.errors() == null
                    ? List.of()
                    : status.errors().stream()
                            .filter(Objects::nonNull)
                            .map(WhatsAppWebhookPayload.DeliveryError::code)
                            .filter(Objects::nonNull)
                            .toList();
            LOGGER.warn("Falha na entrega pelo WhatsApp: messageId={}, status={}, errorCodes={}",
                    status.id(), status.status(), errorCodes);
            return;
        }

        LOGGER.info("Status de entrega do WhatsApp: messageId={}, status={}", status.id(), status.status());
    }
}
