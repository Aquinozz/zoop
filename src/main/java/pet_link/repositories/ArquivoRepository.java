package pet_link.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import pet_link.models.ArquivoModel;

public interface ArquivoRepository extends JpaRepository<ArquivoModel, String> {
}
