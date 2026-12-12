package pet_link.repositories;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pet_link.enums.AppointmentStatus;
import pet_link.models.AppointmentModel;
import pet_link.utils.Intervalo;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<AppointmentModel, Long> {

    long countByStatus(AppointmentStatus status);

    List<AppointmentModel> findByStatusAndDataHoraBetween(AppointmentStatus status, LocalDateTime inicio, LocalDateTime fim);

    boolean existsByTutor_IdAndPrestador_Id(Long tutorId, Long prestadorId);

    boolean existsByTutor_IdAndPrestador_IdAndStatusAndDataHoraBefore(Long tutorId, Long prestadorId, AppointmentStatus status, LocalDateTime antes);

    // O perfil profissional de cada usuário vem junto: o lado inverso do @OneToOne em Users não fica LAZY e, sem
    // isto, saía uma consulta em prestador_model por usuário de cada agendamento (1.200 para 600 atendimentos).
    @EntityGraph(attributePaths = {"tutor", "tutor.prestador", "pet", "pet.tutor", "pet.tutor.prestador", "prestador", "prestador.prestador"})
    List<AppointmentModel> findByTutor_Id(Long tutorId);

    /** Este agendamento da série e os seguintes. */
    List<AppointmentModel> findBySerieAndDataHoraGreaterThanEqualOrderByDataHoraAsc(String serie, LocalDateTime aPartirDe);

    @EntityGraph(attributePaths = {"tutor", "tutor.prestador", "pet", "pet.tutor", "pet.tutor.prestador", "prestador", "prestador.prestador"})
    List<AppointmentModel> findByPrestador_Id(Long prestadorId);

    @Override
    @EntityGraph(attributePaths = {"tutor", "tutor.prestador", "pet", "pet.tutor", "pet.tutor.prestador", "prestador", "prestador.prestador"})
    List<AppointmentModel> findAll();

    Optional<AppointmentModel> findByIdAndTutor_Id(Long id, Long tutorId);

    @EntityGraph(attributePaths = {"tutor", "tutor.prestador", "pet", "pet.tutor", "pet.tutor.prestador", "prestador", "prestador.prestador"})
    List<AppointmentModel> findByTutor_IdAndDataHoraGreaterThanEqualAndDataHoraLessThan(Long tutorId, LocalDateTime inicio, LocalDateTime fim);

    @EntityGraph(attributePaths = {"tutor", "tutor.prestador", "pet", "pet.tutor", "pet.tutor.prestador", "prestador", "prestador.prestador"})
    List<AppointmentModel> findByPrestador_IdAndDataHoraGreaterThanEqualAndDataHoraLessThan(Long prestadorId, LocalDateTime inicio, LocalDateTime fim);

    @EntityGraph(attributePaths = {"tutor", "tutor.prestador", "pet", "pet.tutor", "pet.tutor.prestador", "prestador", "prestador.prestador"})
    List<AppointmentModel> findByDataHoraGreaterThanEqualAndDataHoraLessThan(LocalDateTime inicio, LocalDateTime fim);

    // ---- Agregações dos relatórios do profissional: sempre por prestador e período [inicio, fim) ----

    @Query("""
            select a.status, count(a) from AppointmentModel a
            where a.prestador.id = :prestadorId and a.dataHora >= :inicio and a.dataHora < :fim
            group by a.status
            """)
    List<Object[]> contarPorStatus(@Param("prestadorId") Long prestadorId,
                                   @Param("inicio") LocalDateTime inicio, @Param("fim") LocalDateTime fim);

    @Query("""
            select a.servico, count(a) from AppointmentModel a
            where a.prestador.id = :prestadorId and a.dataHora >= :inicio and a.dataHora < :fim
            group by a.servico
            order by count(a) desc
            """)
    List<Object[]> contarPorServico(@Param("prestadorId") Long prestadorId,
                                    @Param("inicio") LocalDateTime inicio, @Param("fim") LocalDateTime fim);

    @Query("""
            select cast(a.dataHora as LocalDate), a.status, count(a) from AppointmentModel a
            where a.prestador.id = :prestadorId and a.dataHora >= :inicio and a.dataHora < :fim
            group by cast(a.dataHora as LocalDate), a.status
            """)
    List<Object[]> contarPorDiaEStatus(@Param("prestadorId") Long prestadorId,
                                       @Param("inicio") LocalDateTime inicio, @Param("fim") LocalDateTime fim);

    /** Uma linha: tutores distintos, pets distintos e atendimentos domiciliares. */
    @Query("""
            select count(distinct a.tutor.id), count(distinct a.pet.id),
                   coalesce(sum(case when a.atendimentoDomiciliar = true then 1 else 0 end), 0)
            from AppointmentModel a
            where a.prestador.id = :prestadorId and a.dataHora >= :inicio and a.dataHora < :fim
            """)
    List<Object[]> contarClientesPetsEDomiciliares(@Param("prestadorId") Long prestadorId,
                                                   @Param("inicio") LocalDateTime inicio, @Param("fim") LocalDateTime fim);

    /** Tutores do período que nunca tinham agendado com o profissional antes dele. */
    @Query("""
            select count(distinct a.tutor.id) from AppointmentModel a
            where a.prestador.id = :prestadorId and a.dataHora >= :inicio and a.dataHora < :fim
              and not exists (
                  select 1 from AppointmentModel b
                  where b.prestador.id = :prestadorId and b.tutor.id = a.tutor.id and b.dataHora < :inicio)
            """)
    long contarClientesNovos(@Param("prestadorId") Long prestadorId,
                             @Param("inicio") LocalDateTime inicio, @Param("fim") LocalDateTime fim);

    @Query("""
            select a.tutor.nome, count(a) from AppointmentModel a
            where a.prestador.id = :prestadorId and a.dataHora >= :inicio and a.dataHora < :fim
            group by a.tutor.id, a.tutor.nome
            order by count(a) desc, a.tutor.nome asc
            """)
    List<Object[]> contarPorCliente(@Param("prestadorId") Long prestadorId,
                                    @Param("inicio") LocalDateTime inicio, @Param("fim") LocalDateTime fim,
                                    Pageable pageable);

    /**
     * Existe outro agendamento ativo do prestador cruzando o período [inicio, fim)?
     * O horário que o profissional propôs e o tutor ainda não respondeu também conta como ocupado.
     */
    @Query("""
            select count(a) > 0 from AppointmentModel a
            where a.prestador.id = :prestadorId
              and a.status in :status
              and ((a.dataHora < :fim and a.fimAtendimento > :inicio)
                   or (a.dataHoraProposta < :fim and a.fimProposta > :inicio))
              and a.id <> :ignorarId
            """)
    boolean existeConflito(@Param("prestadorId") Long prestadorId,
                           @Param("status") Collection<AppointmentStatus> status,
                           @Param("inicio") LocalDateTime inicio,
                           @Param("fim") LocalDateTime fim,
                           @Param("ignorarId") Long ignorarId);

    @Query("""
            select new pet_link.utils.Intervalo(a.dataHora, a.fimAtendimento) from AppointmentModel a
            where a.prestador.id = :prestadorId
              and a.status in :status
              and a.dataHora >= :inicio and a.dataHora < :fim
            order by a.dataHora
            """)
    List<Intervalo> horariosOcupados(@Param("prestadorId") Long prestadorId,
                                         @Param("status") Collection<AppointmentStatus> status,
                                         @Param("inicio") LocalDateTime inicio,
                                         @Param("fim") LocalDateTime fim);

    /** Horários propostos pelo profissional que aguardam a resposta do tutor (ficam reservados). */
    @Query("""
            select new pet_link.utils.Intervalo(a.dataHoraProposta, a.fimProposta) from AppointmentModel a
            where a.prestador.id = :prestadorId
              and a.status in :status
              and a.dataHoraProposta >= :inicio and a.dataHoraProposta < :fim
            """)
    List<Intervalo> horariosPropostos(@Param("prestadorId") Long prestadorId,
                                          @Param("status") Collection<AppointmentStatus> status,
                                          @Param("inicio") LocalDateTime inicio,
                                          @Param("fim") LocalDateTime fim);

    /*
     * As três abaixo são as mesmas consultas para o profissional que atende serviços diferentes no mesmo horário: só
     * contam os agendamentos do mesmo serviço (sem diferenciar maiúsculas) e os sem serviço, que ocupam o horário todo.
     */

    @Query("""
            select count(a) > 0 from AppointmentModel a
            where a.prestador.id = :prestadorId
              and a.status in :status
              and ((a.dataHora < :fim and a.fimAtendimento > :inicio)
                   or (a.dataHoraProposta < :fim and a.fimProposta > :inicio))
              and a.id <> :ignorarId
              and (a.servico is null or trim(a.servico) = '' or lower(trim(a.servico)) = lower(:servico))
            """)
    boolean existeConflitoDoServico(@Param("prestadorId") Long prestadorId,
                                    @Param("status") Collection<AppointmentStatus> status,
                                    @Param("inicio") LocalDateTime inicio,
                                    @Param("fim") LocalDateTime fim,
                                    @Param("servico") String servico,
                                    @Param("ignorarId") Long ignorarId);

    @Query("""
            select new pet_link.utils.Intervalo(a.dataHora, a.fimAtendimento) from AppointmentModel a
            where a.prestador.id = :prestadorId
              and a.status in :status
              and a.dataHora >= :inicio and a.dataHora < :fim
              and (a.servico is null or trim(a.servico) = '' or lower(trim(a.servico)) = lower(:servico))
            order by a.dataHora
            """)
    List<Intervalo> horariosOcupadosDoServico(@Param("prestadorId") Long prestadorId,
                                                  @Param("status") Collection<AppointmentStatus> status,
                                                  @Param("inicio") LocalDateTime inicio,
                                                  @Param("fim") LocalDateTime fim,
                                                  @Param("servico") String servico);

    @Query("""
            select new pet_link.utils.Intervalo(a.dataHoraProposta, a.fimProposta) from AppointmentModel a
            where a.prestador.id = :prestadorId
              and a.status in :status
              and a.dataHoraProposta >= :inicio and a.dataHoraProposta < :fim
              and (a.servico is null or trim(a.servico) = '' or lower(trim(a.servico)) = lower(:servico))
            """)
    List<Intervalo> horariosPropostosDoServico(@Param("prestadorId") Long prestadorId,
                                                   @Param("status") Collection<AppointmentStatus> status,
                                                   @Param("inicio") LocalDateTime inicio,
                                                   @Param("fim") LocalDateTime fim,
                                                   @Param("servico") String servico);
}