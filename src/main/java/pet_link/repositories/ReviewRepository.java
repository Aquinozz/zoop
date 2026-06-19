package pet_link.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import pet_link.models.ReviewModel;

public interface ReviewRepository extends JpaRepository<ReviewModel, Long> {
}
