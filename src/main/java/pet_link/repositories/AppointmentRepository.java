package pet_link.repositories;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pet_link.enums.AppointmentStatus;
import pet_link.models.AppointmentModel;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<AppointmentModel, Long> {

    @EntityGraph(attributePaths = {"tutor", "pet", "pet.tutor", "prestador"})
    List<AppointmentModel> findByTutor_Id(Long tutorId);

    @EntityGraph(attributePaths = {"tutor", "pet", "pet.tutor", "prestador"})
    List<AppointmentModel> findByPrestador_Id(Long prestadorId);

    @Override
    @EntityGraph(attributePaths = {"tutor", "pet", "pet.tutor", "prestador"})
    List<AppointmentModel> findAll();

    Optional<AppointmentModel> findByIdAndTutor_Id(Long id, Long tutorId);

    @EntityGraph(attributePaths = {"tutor", "pet", "pet.tutor", "prestador"})
    List<AppointmentModel> findByTutor_IdAndDataHoraGreaterThanEqualAndDataHoraLessThan(Long tutorId, LocalDateTime inicio, LocalDateTime fim);

    @EntityGraph(attributePaths = {"tutor", "pet", "pet.tutor", "prestador"})
    List<AppointmentModel> findByPrestador_IdAndDataHoraGreaterThanEqualAndDataHoraLessThan(Long prestadorId, LocalDateTime inicio, LocalDateTime fim);

    @EntityGraph(attributePaths = {"tutor", "pet", "pet.tutor", "prestador"})
    List<AppointmentModel> findByDataHoraGreaterThanEqualAndDataHoraLessThan(LocalDateTime inicio, LocalDateTime fim);

    /** Existe outro agendamento ativo do prestador começando dentro da janela (inicio, fim)? */
    @Query("""
            select count(a) > 0 from AppointmentModel a
            where a.prestador.id = :prestadorId
              and a.status in :status
              and a.dataHora > :inicio and a.dataHora < :fim
              and a.id <> :ignorarId
            """)
    boolean existeConflito(@Param("prestadorId") Long prestadorId,
                           @Param("status") Collection<AppointmentStatus> status,
                           @Param("inicio") LocalDateTime inicio,
                           @Param("fim") LocalDateTime fim,
                           @Param("ignorarId") Long ignorarId);

    @Query("""
            select a.dataHora from AppointmentModel a
            where a.prestador.id = :prestadorId
              and a.status in :status
              and a.dataHora >= :inicio and a.dataHora < :fim
            order by a.dataHora
            """)
    List<LocalDateTime> horariosOcupados(@Param("prestadorId") Long prestadorId,
                                         @Param("status") Collection<AppointmentStatus> status,
                                         @Param("inicio") LocalDateTime inicio,
                                         @Param("fim") LocalDateTime fim);
}