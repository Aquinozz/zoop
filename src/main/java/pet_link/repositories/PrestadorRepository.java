package pet_link.repositories;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pet_link.enums.AssinaturaStatus;
import pet_link.models.PrestadorModel;

import java.util.List;
import java.util.Optional;

public interface PrestadorRepository extends JpaRepository<PrestadorModel, Long>, JpaSpecificationExecutor<PrestadorModel> {

    /** Busca: o usuário de cada profissional vem na mesma consulta (era uma por resultado). */
    @Override
    @EntityGraph(attributePaths = {"user"})
    Page<PrestadorModel> findAll(Specification<PrestadorModel> spec, Pageable pageable);

    /** Pares bairro/cidade distintos, para filtros e sugestões de local. */
    @Query("""
        select distinct p.bairro, p.cidade from PrestadorModel p
        where p.bairro is not null and p.bairro <> ''
        order by p.bairro
        """)
    List<Object[]> findLocaisDistintos();

    Optional<PrestadorModel> findByStripeSubscriptionId(String stripeSubscriptionId);

    /** Situação da mensalidade de um profissional pelo e-mail de login; vazio para quem não é profissional ou é isento sem registro. */
    @Query("select p.assinaturaStatus from PrestadorModel p where p.user.email = :email")
    Optional<AssinaturaStatus> findAssinaturaStatusPorEmail(@Param("email") String email);


    @Query("""
        select p from PrestadorModel p
        where p.latitude is not null
          and p.longitude is not null
          and p.latitude between :latMin and :latMax
          and p.longitude between :lngMin and :lngMax
          and (p.assinaturaStatus is null or p.assinaturaStatus in (
               pet_link.enums.AssinaturaStatus.ISENTO, pet_link.enums.AssinaturaStatus.EM_TESTE, pet_link.enums.AssinaturaStatus.ATIVA))
          and (p.user.ativo is null or p.user.ativo = true)
          """)
    List<PrestadorModel> findByBoundingBox(
            @Param("latMin") double latMin,
            @Param("latMax") double latMax,
            @Param("lngMin") double lngMin,
            @Param("lngMax") double lngMax
    );

    @Query(value = """
        select p.* from prestador_model p
        join users u on u.id = p.user_id
        where p.avaliacao_media is not null and p.avaliacao_media > 0
          and (p.assinatura_status is null or p.assinatura_status in ('ISENTO', 'EM_TESTE', 'ATIVA'))
          and (u.ativo is null or u.ativo = true)
        order by p.avaliacao_media desc
        limit :limit
        """, nativeQuery = true)
    List<PrestadorModel> findTopByAvaliacaoMediaDesc(@Param("limit") int limit);
}
