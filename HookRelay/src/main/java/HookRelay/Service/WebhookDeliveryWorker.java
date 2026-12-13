package HookRelay.Service;

import HookRelay.DTOs.ClaimedJobSnapshot;
import HookRelay.DTOs.WebhookDeliveryResult;
import HookRelay.Enum.AttemptOutcome;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class WebhookDeliveryWorker {

    private static final Logger log = LoggerFactory.getLogger(WebhookDeliveryWorker.class);

    private final DeliveryJobLeaseService deliveryJobLeaseService;
    private final WebhookHttpSender webhookHttpSender;
    private final BackoffPolicy backoffPolicy;
    private final int batchSize;
    private final String workerId;

    public WebhookDeliveryWorker(
            DeliveryJobLeaseService deliveryJobLeaseService,
            WebhookHttpSender webhookHttpSender,
            BackoffPolicy backoffPolicy,
            @Value("${hookrelay.worker.batch-size:20}") int batchSize,
            @Value("${hookrelay.worker.id:}") String configuredWorkerId
    ) {
        this.deliveryJobLeaseService = deliveryJobLeaseService;
        this.webhookHttpSender = webhookHttpSender;
        this.backoffPolicy = backoffPolicy;
        this.batchSize = Math.max(1, batchSize);
        this.workerId = resolveWorkerId(configuredWorkerId);
    }

    @Scheduled(fixedDelayString = "${hookrelay.worker.poll-interval-ms:1000}")
    public void pollAndDeliver() {
        List<ClaimedJobSnapshot> batch;
        try {
            batch = deliveryJobLeaseService.claimNextBatch(workerId, batchSize);
        } catch (Exception ex) {
            log.error("Worker {} failed to claim delivery job batch", workerId, ex);
            return;
        }

        if (batch.isEmpty()) {
            return;
        }

        for (ClaimedJobSnapshot snapshot : batch) {
            processClaimedJob(snapshot);
        }
    }

    private void processClaimedJob(ClaimedJobSnapshot snapshot) {
        try {
            if (!snapshot.endpointActive()) {
                deliveryJobLeaseService.finalizeAttempt(
                        snapshot,
                        AttemptOutcome.FAILED_NON_RETRYABLE,
                        null,
                        null,
                        0L,
                        "Target endpoint is inactive",
                        null
                );
                return;
            }

            WebhookDeliveryResult result = webhookHttpSender.send(snapshot);
            Instant nextRetryAt = isRetryable(result.outcome())
                    ? backoffPolicy.nextRetryAt(snapshot.attemptNumber(), Instant.now())
                    : null;

            deliveryJobLeaseService.finalizeAttempt(
                    snapshot,
                    result.outcome(),
                    result.requestHeaders(),
                    result.responseStatus(),
                    result.latencyMs(),
                    result.errorMessage(),
                    nextRetryAt
            );
        } catch (Exception ex) {
            log.error(
                    "Unexpected error delivering job {} (attempt {})",
                    snapshot.jobId(),
                    snapshot.attemptNumber(),
                    ex
            );
            Instant nextRetryAt = backoffPolicy.nextRetryAt(snapshot.attemptNumber(), Instant.now());
            deliveryJobLeaseService.finalizeAttempt(
                    snapshot,
                    AttemptOutcome.NETWORK_ERROR,
                    null,
                    null,
                    0L,
                    ex.getClass().getSimpleName() + ": " + ex.getMessage(),
                    nextRetryAt
            );
        }
    }

    private boolean isRetryable(AttemptOutcome outcome) {
        return outcome == AttemptOutcome.FAILED_RETRYABLE
                || outcome == AttemptOutcome.TIMEOUT
                || outcome == AttemptOutcome.NETWORK_ERROR;
    }

    private String resolveWorkerId(String configuredWorkerId) {
        if (configuredWorkerId != null && !configuredWorkerId.isBlank()) {
            return configuredWorkerId.trim();
        }
        String host = "local";
        try {
            host = InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException ignored) {
        }
        return host + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
}