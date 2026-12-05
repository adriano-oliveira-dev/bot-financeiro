package com.financeiro.whatsapp.webhook;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

@Service
public class WebhookSignatureVerifier {

    private static final String SIGNATURE_PREFIX = "sha256=";
    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final byte[] appSecret;

    public WebhookSignatureVerifier(
            @Value("${whatsapp.webhook.app-secret}") String appSecret
    ) {
        this.appSecret = appSecret == null
                ? new byte[0]
                : appSecret.getBytes(StandardCharsets.UTF_8);
    }

    public boolean isValid(String signatureHeader, byte[] rawBody) {
        if (appSecret.length == 0
                || signatureHeader == null
                || !signatureHeader.startsWith(SIGNATURE_PREFIX)
                || rawBody == null) {
            return false;
        }

        try {
            byte[] receivedSignature = HexFormat.of().parseHex(
                    signatureHeader.substring(SIGNATURE_PREFIX.length())
            );
            byte[] expectedSignature = calculateSignature(rawBody);
            return MessageDigest.isEqual(expectedSignature, receivedSignature);
        } catch (IllegalArgumentException | GeneralSecurityException exception) {
            return false;
        }
    }

    private byte[] calculateSignature(byte[] rawBody) throws GeneralSecurityException {
        Mac mac = Mac.getInstance(HMAC_ALGORITHM);
        mac.init(new SecretKeySpec(appSecret, HMAC_ALGORITHM));
        return mac.doFinal(rawBody);
    }
}
