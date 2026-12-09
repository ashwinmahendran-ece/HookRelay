package HookRelay.Repository;

import HookRelay.Entity.WebhookEndpoint;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebhookEndpointRepository extends JpaRepository<WebhookEndpoint, String> {

    List<WebhookEndpoint> findByTenantIdAndActiveTrue(String tenantId);

    List<WebhookEndpoint> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    boolean existsByTenantIdAndTargetUrl(@NotBlank @Size(max = 64) String tenantId, String targetUrl);
}