package com.financeiro.whatsapp.messaging;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.Base64;
import java.util.Optional;

@Component
public class ExpenseActionToken {
    private static final String PREFIX = "expense.";
    private final byte[] key;
    private final Clock clock;

    public ExpenseActionToken(@Value("${whatsapp.webhook.app-secret:}") String appSecret, Clock clock) {
        this.key = appSecret.getBytes(StandardCharsets.UTF_8);
        this.clock = clock;
    }

    public String issue(String userId, String action, String data) {
        String value = PREFIX + action + ":" + data + ":" + clock.instant().plusSeconds(600).getEpochSecond();
        return value + ":" + Base64.getUrlEncoder().withoutPadding().encodeToString(sign(userId, value));
    }

    public Optional<Action> read(String userId, String token) {
        if (!token.startsWith(PREFIX) || token.length() > 200) {
            return Optional.empty();
        }
        String[] fields = token.substring(PREFIX.length()).split(":", -1);
        if (fields.length != 4) {
            return Optional.empty();
        }
        try {
            String content = token.substring(0, token.lastIndexOf(':'));
            if (Long.parseLong(fields[2]) <= clock.instant().getEpochSecond()
                    || !MessageDigest.isEqual(sign(userId, content), Base64.getUrlDecoder().decode(fields[3]))) {
                return Optional.empty();
            }
            return Optional.of(new Action(fields[0], fields[1]));
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }

    private byte[] sign(String userId, String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(("expense-management\n" + userId + "\n" + value).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("Não foi possível autenticar a seleção.", error);
        }
    }

    public record Action(String name, String data) {}
}
