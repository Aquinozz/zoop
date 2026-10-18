package pet_link.repositories;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pet_link.models.PetModel;

import java.util.List;
import java.util.Optional;

public interface PetRepository extends JpaRepository<PetModel, Long> {

    List<PetModel> findByTutor_Id(Long tutorId);

    @Override
    @EntityGraph(attributePaths = {"tutor"})
    List<PetModel> findAll();

    Optional<PetModel> findByIdAndTutor_Id(Long id, Long tutorId);

    /** Agendamentos e publicações apontam para o pet; com algum deles o banco recusa a exclusão. */
    @Query("""
            select count(p) > 0 from PetModel p
            where p.id = :id
              and (exists (select a.id from AppointmentModel a where a.pet = p)
                   or exists (select c.id from PostModel c where c.pet = p))
            """)
    boolean temVinculos(@Param("id") Long id);
}