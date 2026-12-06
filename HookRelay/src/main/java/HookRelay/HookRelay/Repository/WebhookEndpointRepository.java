package HookRelay.HookRelay.Repository;

import HookRelay.HookRelay.Entity.WebhookEndpoint;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebhookEndpointRepository extends JpaRepository<WebhookEndpoint, String> {

    List<WebhookEndpoint> findByTenantIdAndActiveTrue(String tenantId);

    List<WebhookEndpoint> findByTenantIdOrderByCreatedAtDesc(String tenantId);
}