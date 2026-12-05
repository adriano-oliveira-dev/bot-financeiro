package com.financeiro.whatsapp.webhook;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Service
public class WebhookVerificationService {

    private final String expectedToken;

    public WebhookVerificationService(
            @Value("${whatsapp.webhook.verify-token}") String expectedToken
    ) {
        this.expectedToken = expectedToken;
    }

    public boolean isValid(String mode, String receivedToken) {
        return "subscribe".equals(mode)
                && expectedToken != null
                && !expectedToken.isBlank()
                && receivedToken != null
                && MessageDigest.isEqual(
                        expectedToken.getBytes(StandardCharsets.UTF_8),
                        receivedToken.getBytes(StandardCharsets.UTF_8)
                );
    }
}
