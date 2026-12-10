package HookRelay.Repository;

import HookRelay.Entity.WebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebhookEventRepository extends JpaRepository<WebhookEvent,String> {
}
