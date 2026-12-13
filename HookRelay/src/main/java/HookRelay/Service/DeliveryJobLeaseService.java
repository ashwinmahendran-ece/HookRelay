package HookRelay.Service;

import HookRelay.DTOs.ClaimedJobSnapshot;
import HookRelay.Entity.DeliveryAttempt;
import HookRelay.Entity.DeliveryJob;
import HookRelay.Entity.WebhookEndpoint;
import HookRelay.Entity.WebhookEvent;
import HookRelay.Enum.AttemptOutcome;
import HookRelay.Enum.JobStatus;
import HookRelay.Repository.DeliveryAttemptRepository;
import HookRelay.Repository.DeliveryJobRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliveryJobLeaseService {

    private final DeliveryJobRepository deliveryJobRepository;
    private final DeliveryAttemptRepository deliveryAttemptRepository;
    private final long leaseDurationSeconds;

    public DeliveryJobLeaseService(
            DeliveryJobRepository deliveryJobRepository,
            DeliveryAttemptRepository deliveryAttemptRepository,
            @Value("${hookrelay.worker.lease-duration-seconds:60}") long leaseDurationSeconds
    ) {
        this.deliveryJobRepository = deliveryJobRepository;
        this.deliveryAttemptRepository = deliveryAttemptRepository;
        this.leaseDurationSeconds = leaseDurationSeconds;
    }

    @Transactional
    public List<ClaimedJobSnapshot> claimNextBatch(String workerId, int batchSize) {
        Instant now = Instant.now();
        Instant lockedUntil = now.plusSeconds(leaseDurationSeconds);
        List<JobStatus> readyStatuses = List.of(JobStatus.PENDING, JobStatus.RETRY_SCHEDULED);

        List<DeliveryJob> candidates = deliveryJobRepository.findDueJobs(
                readyStatuses,
                JobStatus.IN_PROGRESS,
                now,
                PageRequest.of(0, batchSize)
        );

        List<ClaimedJobSnapshot> claimed = new ArrayList<>();

        for (DeliveryJob candidate : candidates) {
            int updated = deliveryJobRepository.claimJobLease(
                    candidate.getId(),
                    readyStatuses,
                    JobStatus.IN_PROGRESS,
                    workerId,
                    lockedUntil,
                    now
            );

            if (updated == 1) {
                WebhookEvent event = candidate.getEvent();
                WebhookEndpoint endpoint = candidate.getEndpoint();
                int nextAttemptNumber = candidate.getAttemptCount() + 1;

                claimed.add(new ClaimedJobSnapshot(
                        candidate.getId(),
                        workerId,
                        nextAttemptNumber,
                        candidate.getMaxAttempts(),
                        event.getId(),
                        event.getEventType(),
                        event.getPayloadJson(),
                        endpoint.getId(),
                        endpoint.getTargetUrl(),
                        endpoint.getSigningSecret(),
                        endpoint.isActive(),
                        endpoint.getTimeoutMs()
                ));
            }
        }

        return claimed;
    }

    @Transactional
    public void finalizeAttempt(
            ClaimedJobSnapshot snapshot,
            AttemptOutcome outcome,
            String requestHeaders,
            Integer responseStatus,
            Long latencyMs,
            String errorMessage,
            Instant nextRetryAt
    ) {
        DeliveryJob job = deliveryJobRepository.findById(snapshot.jobId()).orElse(null);
        if (job == null) {
            return;
        }

        if (job.getStatus() != JobStatus.IN_PROGRESS || !snapshot.workerId().equals(job.getLockedBy())) {
            return;
        }

        DeliveryAttempt attempt = new DeliveryAttempt(
                "att_" + UUID.randomUUID().toString().replace("-", ""),
                job,
                snapshot.attemptNumber(),
                requestHeaders,
                responseStatus,
                latencyMs,
                outcome,
                errorMessage
        );
        deliveryAttemptRepository.save(attempt);

        job.setAttemptCount(snapshot.attemptNumber());
        job.setLockedBy(null);
        job.setLockedUntil(null);

        if (outcome == AttemptOutcome.SUCCESS) {
            job.setStatus(JobStatus.DELIVERED);
            job.setLastError(null);
        } else if (outcome == AttemptOutcome.FAILED_NON_RETRYABLE) {
            job.setStatus(JobStatus.DEAD_LETTER);
            job.setLastError(truncateError(errorMessage));
        } else if (snapshot.attemptNumber() < snapshot.maxAttempts() && nextRetryAt != null) {
            job.setStatus(JobStatus.RETRY_SCHEDULED);
            job.setNextAttemptAt(nextRetryAt);
            job.setLastError(truncateError(errorMessage));
        } else {
            job.setStatus(JobStatus.DEAD_LETTER);
            job.setLastError(truncateError(errorMessage));
        }

        deliveryJobRepository.save(job);
    }

    private String truncateError(String errorMessage) {
        if (errorMessage == null) {
            return null;
        }
        return errorMessage.length() <= 1000 ? errorMessage : errorMessage.substring(0, 1000);
    }
}