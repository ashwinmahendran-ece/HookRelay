package HookRelay.Repository;

import HookRelay.Entity.DeliveryJob;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryJobRepository extends JpaRepository<DeliveryJob,String> {
}
