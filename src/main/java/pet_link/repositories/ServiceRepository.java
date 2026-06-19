package pet_link.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import pet_link.models.ServiceModel;

public interface ServiceRepository extends JpaRepository<ServiceModel, Long> {
}
