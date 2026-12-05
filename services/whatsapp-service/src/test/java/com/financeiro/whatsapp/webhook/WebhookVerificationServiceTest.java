package com.financeiro.whatsapp.webhook;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookVerificationServiceTest {

    @Test
    void shouldAcceptSubscribeModeWithExpectedToken() {
        WebhookVerificationService service =
                new WebhookVerificationService("verify-secret");

        assertThat(service.isValid("subscribe", "verify-secret")).isTrue();
    }

    @Test
    void shouldRejectWrongTokenModeOrEmptyConfiguration() {
        WebhookVerificationService service =
                new WebhookVerificationService("verify-secret");

        assertThat(service.isValid("subscribe", "wrong-secret")).isFalse();
        assertThat(service.isValid("unsubscribe", "verify-secret")).isFalse();
        assertThat(new WebhookVerificationService("")
                .isValid("subscribe", "")).isFalse();
    }
}
