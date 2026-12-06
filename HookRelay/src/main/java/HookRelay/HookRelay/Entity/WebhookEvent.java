package HookRelay.HookRelay.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(
        name = "webhook_events",
        indexes = {
                @Index(name = "idx_events_tenant_created", columnList = "tenant_id, created_at")
        }
)
public class WebhookEvent {

    @Id
    @Column(name = "id", length = 64, nullable = false, updatable = false)
    private String id;

    @Column(name = "tenant_id", length = 64, nullable = false, updatable = false)
    private String tenantId;

    @Column(name = "event_type", length = 128, nullable = false, updatable = false)
    private String eventType;

    @Lob
    @Column(name = "payload_json", columnDefinition = "LONGTEXT", nullable = false, updatable = false)
    private String payloadJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected WebhookEvent() {
    }

    public WebhookEvent(String id, String tenantId, String eventType, String payloadJson) {
        this.id = id;
        this.tenantId = tenantId;
        this.eventType = eventType;
        this.payloadJson = payloadJson;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public String getTenantId() { return tenantId; }
    public String getEventType() { return eventType; }
    public String getPayloadJson() { return payloadJson; }
    public Instant getCreatedAt() { return createdAt; }
}