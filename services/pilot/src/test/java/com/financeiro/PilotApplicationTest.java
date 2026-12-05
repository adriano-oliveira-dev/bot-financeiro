package com.financeiro;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "DB_URL=jdbc:h2:mem:pilot_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "DB_USER=sa",
        "DB_PASSWORD=",
        "WHATSAPP_VERIFY_TOKEN=pilot-test",
        "WHATSAPP_APP_SECRET=pilot-test",
        "WHATSAPP_GRAPH_API_VERSION=v27.0",
        "WHATSAPP_PHONE_NUMBER_ID=123456",
        "WHATSAPP_ACCESS_TOKEN=pilot-test"
})
class PilotApplicationTest {
    @LocalServerPort
    private int port;

    @Test
    void onlyExposesTheProtectedWhatsAppWebhook() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            var challenge = client.send(
                    request("/webhooks/whatsapp?hub.mode=subscribe&hub.verify_token=pilot-test&hub.challenge=42")
                            .GET().build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertThat(challenge.statusCode()).isEqualTo(200);
            assertThat(challenge.body()).isEqualTo("42");

            var unsigned = client.send(
                    request("/webhooks/whatsapp").header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{}")).build(),
                    HttpResponse.BodyHandlers.discarding()
            );
            assertThat(unsigned.statusCode()).isEqualTo(401);

            var expenses = client.send(
                    request("/expenses/total?userId=pilot-test&startDate=2026-11-01&endDate=2026-11-30")
                            .GET().build(),
                    HttpResponse.BodyHandlers.discarding()
            );
            assertThat(expenses.statusCode()).isEqualTo(404);

            var categoryTotals = client.send(
                    request("/expenses/totals-by-category?userId=pilot-test&startDate=2026-11-01&endDate=2026-11-30")
                            .GET().build(),
                    HttpResponse.BodyHandlers.discarding()
            );
            assertThat(categoryTotals.statusCode()).isEqualTo(404);

            var report = client.send(
                    request("/expenses/report?userId=pilot-test&startDate=2026-11-01&endDate=2026-11-30")
                            .GET().build(),
                    HttpResponse.BodyHandlers.discarding()
            );
            assertThat(report.statusCode()).isEqualTo(404);
        }
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
    }
}
