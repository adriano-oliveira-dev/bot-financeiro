package com.financeiro.whatsapp.client;

import com.fasterxml.jackson.annotation.JsonProperty;

record SendTextMessageRequest(
        @JsonProperty("messaging_product") String messagingProduct,
        @JsonProperty("recipient_type") String recipientType,
        String to,
        String type,
        Text text
) {
    static SendTextMessageRequest create(String to, String body) {
        return new SendTextMessageRequest(
                "whatsapp",
                "individual",
                to,
                "text",
                new Text(false, body)
        );
    }

    record Text(
            @JsonProperty("preview_url") boolean previewUrl,
            String body
    ) {
    }
}
