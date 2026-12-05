package com.financeiro.whatsapp.webhook;

import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookSignatureVerifierTest {

    private static final String APP_SECRET = "test-app-secret";

    @Test
    void shouldAcceptValidHmacForExactRawBody() throws Exception {
        byte[] rawBody = "{\"message\":\"gastei 10 com feira\"}"
                .getBytes(StandardCharsets.UTF_8);
        String signature = signatureFor(rawBody);
        WebhookSignatureVerifier verifier = new WebhookSignatureVerifier(APP_SECRET);

        assertThat(verifier.isValid(signature, rawBody)).isTrue();
    }

    @Test
    void shouldRejectChangedBodyMissingSignatureAndInvalidHex() throws Exception {
        byte[] rawBody = "{\"message\":\"original\"}"
                .getBytes(StandardCharsets.UTF_8);
        WebhookSignatureVerifier verifier = new WebhookSignatureVerifier(APP_SECRET);

        assertThat(verifier.isValid(
                signatureFor(rawBody),
                "{\"message\":\"changed\"}".getBytes(StandardCharsets.UTF_8)
        )).isFalse();
        assertThat(verifier.isValid(null, rawBody)).isFalse();
        assertThat(verifier.isValid("sha256=not-hex", rawBody)).isFalse();
    }

    @Test
    void shouldRejectAllRequestsWhenAppSecretIsNotConfigured() throws Exception {
        byte[] rawBody = "{}".getBytes(StandardCharsets.UTF_8);

        assertThat(new WebhookSignatureVerifier("")
                .isValid(signatureFor(rawBody), rawBody)).isFalse();
    }

    private String signatureFor(byte[] rawBody) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(
                APP_SECRET.getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"
        ));
        return "sha256=" + HexFormat.of().formatHex(mac.doFinal(rawBody));
    }
}
