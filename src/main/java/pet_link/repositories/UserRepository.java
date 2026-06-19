package pet_link.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import pet_link.models.UserModel;

public interface UserRepository extends JpaRepository<UserModel, Long> {
}
