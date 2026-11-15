package pet_link.repositories;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pet_link.models.Users;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<Users, Long> {

    /** Usuário da requisição: papéis e perfil profissional na mesma consulta (eram três). */
    @EntityGraph(attributePaths = {"roles", "prestador"})
    Optional<Users> findByEmail(String email);

    boolean existsByEmail(String email);

    long countByRoles_Nome(String nome);

    Page<Users> findByNomeContainingIgnoreCaseOrEmailContainingIgnoreCase(String nome, String email, Pageable pageable);

    /**
     * Trava a linha do usuário até o fim da transação. Usado para que dois agendamentos
     * simultâneos do mesmo profissional sejam verificados um de cada vez.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Users u where u.id = :id")
    Optional<Users> travarPorId(@Param("id") Long id);

    @Query("""
            select distinct u from Users u
            left join fetch u.prestador
            where u.id in (select uu.id from Users uu join uu.roles r where r.nome = :role)
            """)
    List<Users> findAllByRoleComPrestador(@Param("role") String role);

    /** Conta que ainda pode usar o site: existe com esse e-mail e não foi desativada nem excluída. */
    @Query("select count(u) > 0 from Users u where u.email = :email and (u.ativo is null or u.ativo = true)")
    boolean contaAtivaPorEmail(@Param("email") String email);

    /** Membros ativos da comunidade pelo nome (de tutor ou do perfil profissional), sem a equipe do Zoop. */
    @Query("""
            select u from Users u left join u.prestador p
            where (u.ativo is null or u.ativo = true)
              and (lower(u.nome) like lower(concat('%', :termo, '%')) or lower(p.nome) like lower(concat('%', :termo, '%')))
              and not exists (select r from u.roles r where r.nome = 'ROLE_ADMIN')
            order by u.nome
            """)
    List<Users> buscarMembros(@Param("termo") String termo, Pageable pageable);
}
