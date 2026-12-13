package HookRelay.Service;

import HookRelay.DTOs.ClaimedJobSnapshot;
import HookRelay.DTOs.WebhookDeliveryResult;
import HookRelay.Enum.AttemptOutcome;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class WebhookHttpSender {

    private final HttpClient httpClient;
    private final WebhookSigner webhookSigner;

    public WebhookHttpSender(WebhookSigner webhookSigner) {
        this.webhookSigner = webhookSigner;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public WebhookDeliveryResult send(ClaimedJobSnapshot snapshot) {
        long startNanos = System.nanoTime();
        long timestampSeconds = Instant.now().getEpochSecond();
        String signatureHeader = webhookSigner.sign(
                snapshot.signingSecret(),
                timestampSeconds,
                snapshot.payloadJson()
        );

        String formattedHeaders = formatHeaders(snapshot, timestampSeconds, signatureHeader);

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(snapshot.targetUrl()))
                    .timeout(Duration.ofMillis(snapshot.timeoutMs()))
                    .header("Content-Type", "application/json")
                    .header("X-HookRelay-Event-Id", snapshot.eventId())
                    .header("X-HookRelay-Event-Type", snapshot.eventType())
                    .header("X-HookRelay-Delivery-Id", snapshot.jobId())
                    .header("X-HookRelay-Timestamp", Long.toString(timestampSeconds))
                    .header("X-HookRelay-Signature", signatureHeader)
                    .POST(HttpRequest.BodyPublishers.ofString(snapshot.payloadJson(), StandardCharsets.UTF_8))
                    .build();

            HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            long latencyMs = elapsedMillis(startNanos);
            int statusCode = response.statusCode();

            AttemptOutcome outcome = classifyStatus(statusCode);
            String errorMessage = (outcome == AttemptOutcome.SUCCESS)
                    ? null
                    : "HTTP " + statusCode + " received from " + snapshot.targetUrl();

            return new WebhookDeliveryResult(outcome, formattedHeaders, statusCode, latencyMs, errorMessage);

        } catch (HttpTimeoutException ex) {
            long latencyMs = elapsedMillis(startNanos);
            return new WebhookDeliveryResult(
                    AttemptOutcome.TIMEOUT,
                    formattedHeaders,
                    null,
                    latencyMs,
                    "Request timed out after " + snapshot.timeoutMs() + "ms"
            );
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            long latencyMs = elapsedMillis(startNanos);
            return new WebhookDeliveryResult(
                    AttemptOutcome.NETWORK_ERROR,
                    formattedHeaders,
                    null,
                    latencyMs,
                    "Delivery interrupted: " + ex.getMessage()
            );
        } catch (Exception ex) {
            long latencyMs = elapsedMillis(startNanos);
            return new WebhookDeliveryResult(
                    AttemptOutcome.NETWORK_ERROR,
                    formattedHeaders,
                    null,
                    latencyMs,
                    ex.getClass().getSimpleName() + ": " + ex.getMessage()
            );
        }
    }

    private AttemptOutcome classifyStatus(int statusCode) {
        if (statusCode >= 200 && statusCode < 300) {
            return AttemptOutcome.SUCCESS;
        }
        if (statusCode == 408 || statusCode == 429 || (statusCode >= 500 && statusCode < 600)) {
            return AttemptOutcome.FAILED_RETRYABLE;
        }
        return AttemptOutcome.FAILED_NON_RETRYABLE;
    }

    private String formatHeaders(ClaimedJobSnapshot snapshot, long timestampSeconds, String signatureHeader) {
        return "Content-Type: application/json\n"
                + "X-HookRelay-Event-Id: " + snapshot.eventId() + "\n"
                + "X-HookRelay-Event-Type: " + snapshot.eventType() + "\n"
                + "X-HookRelay-Delivery-Id: " + snapshot.jobId() + "\n"
                + "X-HookRelay-Timestamp: " + timestampSeconds + "\n"
                + "X-HookRelay-Signature: " + signatureHeader;
    }

    private long elapsedMillis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }
}