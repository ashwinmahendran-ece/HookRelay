package HookRelay.HookRelay.Entity;

import HookRelay.HookRelay.Enum.AttemptOutcome;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(
        name = "delivery_attempts",
        indexes = {
                @Index(name = "idx_attempts_job_number", columnList = "job_id, attempt_number")
        }
)
public class DeliveryAttempt {

    @Id
    @Column(name = "id", length = 64, nullable = false, updatable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false, updatable = false)
    private DeliveryJob job;

    @Column(name = "attempt_number", nullable = false, updatable = false)
    private int attemptNumber;

    @Lob
    @Column(name = "request_headers", columnDefinition = "TEXT", updatable = false)
    private String requestHeaders;

    @Column(name = "response_status", updatable = false)
    private Integer responseStatus;

    @Column(name = "latency_ms", updatable = false)
    private Long latencyMs;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", length = 32, nullable = false, updatable = false)
    private AttemptOutcome outcome;

    @Lob
    @Column(name = "error_message", columnDefinition = "TEXT", updatable = false)
    private String errorMessage;

    @Column(name = "attempted_at", nullable = false, updatable = false)
    private Instant attemptedAt;

    protected DeliveryAttempt() {
    }

    public DeliveryAttempt(
            String id,
            DeliveryJob job,
            int attemptNumber,
            String requestHeaders,
            Integer responseStatus,
            Long latencyMs,
            AttemptOutcome outcome,
            String errorMessage
    ) {
        this.id = id;
        this.job = job;
        this.attemptNumber = attemptNumber;
        this.requestHeaders = requestHeaders;
        this.responseStatus = responseStatus;
        this.latencyMs = latencyMs;
        this.outcome = outcome;
        this.errorMessage = errorMessage;
    }

    @PrePersist
    void onCreate() {
        this.attemptedAt = Instant.now();
    }

    public String getId() { return id; }
    public DeliveryJob getJob() { return job; }
    public int getAttemptNumber() { return attemptNumber; }
    public String getRequestHeaders() { return requestHeaders; }
    public Integer getResponseStatus() { return responseStatus; }
    public Long getLatencyMs() { return latencyMs; }
    public AttemptOutcome getOutcome() { return outcome; }
    public String getErrorMessage() { return errorMessage; }
    public Instant getAttemptedAt() { return attemptedAt; }
}