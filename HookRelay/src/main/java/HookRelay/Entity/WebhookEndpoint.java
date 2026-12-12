package HookRelay.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(
        name = "webhook_endpoints",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_endpoint_tenant_url", columnNames = {"tenant_id", "target_url"})
        },
        indexes = {
                @Index(name = "idx_endpoints_tenant_active", columnList = "tenant_id, is_active")
        }
)
public class WebhookEndpoint {

    @Id
    @Column(name = "id", length = 64, nullable = false, updatable = false)
    private String id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "target_url", length = 2048, nullable = false)
    private String targetUrl;

    @Column(name = "signing_secret", length = 255, nullable = false)
    private String signingSecret;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "timeout_ms", nullable = false)
    private int timeoutMs = 5000;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts = 6;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public WebhookEndpoint() {
    }

    public WebhookEndpoint(
            String id,
            String tenantId,
            String targetUrl,
            String signingSecret,
            boolean active,
            int timeoutMs,
            int maxAttempts
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.targetUrl = targetUrl;
        this.signingSecret = signingSecret;
        this.active = active;
        this.timeoutMs = timeoutMs;
        this.maxAttempts = maxAttempts;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    public String getTargetUrl() { return targetUrl; }
    public void setTargetUrl(String targetUrl) { this.targetUrl = targetUrl; }

    public String getSigningSecret() { return signingSecret; }
    public void setSigningSecret(String signingSecret) { this.signingSecret = signingSecret; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public int getTimeoutMs() { return timeoutMs; }
    public void setTimeoutMs(int timeoutMs) { this.timeoutMs = timeoutMs; }

    public int getMaxAttempts() { return maxAttempts; }
    public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}