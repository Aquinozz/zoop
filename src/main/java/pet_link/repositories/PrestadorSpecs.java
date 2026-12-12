package pet_link.repositories;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import pet_link.enums.AssinaturaStatus;
import pet_link.enums.PrestadorType;
import pet_link.models.HorarioDia;
import pet_link.models.PrestadorModel;

import java.text.Normalizer;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Filtros da busca pública de prestadores. Comparações ignoram maiúsculas e acentos. */
public final class PrestadorSpecs {

    private static final List<AssinaturaStatus> EM_DIA = List.of(AssinaturaStatus.ISENTO, AssinaturaStatus.EM_TESTE, AssinaturaStatus.ATIVA);
    private static final String COM_ACENTO = "áàâãäéèêëíìîïóòôõöúùûüç";
    private static final String SEM_ACENTO = "aaaaaeeeeiiiiooooouuuuc";

    /** Rótulos exibidos na interface, para que "veterin" também encontre pelo tipo. */
    private static final Map<PrestadorType, String> ROTULOS = Map.of(
            PrestadorType.CLINICA_VETERINARIA, "clinica veterinaria",
            PrestadorType.VETERINARIO, "medico-veterinario veterinario",
            PrestadorType.PETSHOP, "petshop pet shop",
            PrestadorType.PASSEADOR, "passeador passeio",
            PrestadorType.CRECHE_PET, "hospedagem creche hotel",
            PrestadorType.BANHO_E_TOSA, "banho e tosa",
            PrestadorType.PET_SITTER, "cuidador de pets pet sitter");

    private PrestadorSpecs() {
    }

    public static String normalizar(String texto) {
        if (texto == null) return "";
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase().trim();
    }

    private static Expression<String> semAcento(CriteriaBuilder cb, Expression<String> campo) {
        return cb.function("translate", String.class, cb.lower(cb.coalesce(campo, "")), cb.literal(COM_ACENTO), cb.literal(SEM_ACENTO));
    }

    private static List<String> termos(String texto) {
        return Arrays.stream(normalizar(texto).split("[\\s,]+")).filter(t -> !t.isBlank()).toList();
    }

    /**
     * @param q       texto livre; cada palavra precisa aparecer em nome, serviços, descrição ou tipo
     * @param tipos   restringe aos tipos informados (vazio = todos)
     * @param local   cidade ou bairro; basta uma das palavras (com 3+ letras) casar
     * @param bairros restringe aos bairros informados (vazio = todos)
     * @param notaMin avaliação média mínima (null = sem mínimo)
     * @param incluirSemAssinatura true também devolve quem não está com a mensalidade em dia (uso do admin)
     * @param porNome true ordena por nome; false ordena pelas melhores notas (sem nota por último) e depois nome
     */
    public static Specification<PrestadorModel> busca(String q, Collection<PrestadorType> tipos, String local,
                                                      Collection<String> bairros, Double notaMin, boolean porNome,
                                                      boolean incluirSemAssinatura) {
        return busca(q, tipos, local, bairros, notaMin, null, porNome ? "nome" : "avaliacao", incluirSemAssinatura);
    }

    /**
     * @param precoMax só quem tem algum serviço até esse valor (quem está todo "A combinar" sai)
     * @param ordem "nome", "preco" (menor preço primeiro, "A combinar" por último) ou as melhores notas
     */
    public static Specification<PrestadorModel> busca(String q, Collection<PrestadorType> tipos, String local,
                                                      Collection<String> bairros, Double notaMin, BigDecimal precoMax,
                                                      String ordem, boolean incluirSemAssinatura) {
        return (root, query, cb) -> {
            List<Predicate> filtros = new ArrayList<>();
            filtros.add(cb.isNotNull(root.get("user")));
            // A busca pública só mostra quem está com a mensalidade em dia; o admin vê todos.
            if (!incluirSemAssinatura) {
                filtros.add(cb.or(cb.isNull(root.get("assinaturaStatus")), root.get("assinaturaStatus").in(EM_DIA)));
                filtros.add(cb.or(cb.isNull(root.get("user").get("ativo")), cb.isTrue(root.get("user").get("ativo"))));
            }

            for (String termo : termos(q)) {
                String like = "%" + termo + "%";
                List<Predicate> alternativas = new ArrayList<>(List.of(
                        cb.like(semAcento(cb, root.get("nome")), like),
                        cb.like(semAcento(cb, root.get("servicos")), like),
                        cb.like(semAcento(cb, root.get("descricao")), like)));
                List<PrestadorType> tiposDoTermo = ROTULOS.entrySet().stream()
                        .filter(e -> e.getValue().contains(termo))
                        .map(Map.Entry::getKey)
                        .toList();
                if (!tiposDoTermo.isEmpty()) alternativas.add(root.get("type").in(tiposDoTermo));
                filtros.add(cb.or(alternativas.toArray(Predicate[]::new)));
            }

            if (tipos != null && !tipos.isEmpty()) filtros.add(root.get("type").in(tipos));

            List<Predicate> locais = termos(local).stream()
                    .filter(t -> t.length() > 2)
                    .flatMap(t -> List.of(
                            cb.like(semAcento(cb, root.get("bairro")), "%" + t + "%"),
                            cb.like(semAcento(cb, root.get("cidade")), "%" + t + "%")).stream())
                    .toList();
            if (!locais.isEmpty()) filtros.add(cb.or(locais.toArray(Predicate[]::new)));

            if (bairros != null && !bairros.isEmpty()) {
                filtros.add(semAcento(cb, root.get("bairro")).in(bairros.stream().map(PrestadorSpecs::normalizar).toList()));
            }

            if (notaMin != null && notaMin > 0) filtros.add(cb.greaterThanOrEqualTo(root.get("avaliacaoMedia"), notaMin));
            if (precoMax != null) filtros.add(cb.lessThanOrEqualTo(root.get("precoMinimo"), precoMax));

            // A ordenação fica aqui (e não no Pageable) para tratar nota nula como zero; a consulta de contagem não ordena.
            if (query != null && query.getResultType() != Long.class && query.getResultType() != long.class) {
                Expression<String> nome = cb.lower(root.get("nome"));
                if ("nome".equalsIgnoreCase(ordem)) {
                    query.orderBy(cb.asc(nome), cb.asc(root.get("id")));
                } else if ("preco".equalsIgnoreCase(ordem)) {
                    Expression<BigDecimal> preco = root.get("precoMinimo");
                    query.orderBy(cb.asc(cb.selectCase().when(cb.isNull(preco), 1).otherwise(0)), cb.asc(preco), cb.asc(nome), cb.asc(root.get("id")));
                } else {
                    query.orderBy(cb.desc(cb.coalesce(root.<Double>get("avaliacaoMedia"), 0.0)), cb.asc(nome), cb.asc(root.get("id")));
                }
            }

            return cb.and(filtros.toArray(Predicate[]::new));
        };
    }

    /**
     * Quem atende no dia: tem período na semana para aquele dia e não bloqueou a data. Quem não configurou a semana
     * (só o texto de horário) fica de fora, porque não dá para saber.
     */
    // ponytail: não olha se ainda sobra horário livre no dia; checar a agenda de cada um se a busca pedir "com vaga".
    public static Specification<PrestadorModel> atendeNoDia(LocalDate dia) {
        return (root, query, cb) -> {
            Subquery<Long> naSemana = query.subquery(Long.class);
            Root<PrestadorModel> p = naSemana.from(PrestadorModel.class);
            Join<PrestadorModel, HorarioDia> horario = p.join("horarios");
            naSemana.select(p.get("id")).where(cb.equal(p.get("id"), root.get("id")), cb.equal(horario.get("dia"), dia.getDayOfWeek()));

            Subquery<Long> bloqueado = query.subquery(Long.class);
            Root<PrestadorModel> b = bloqueado.from(PrestadorModel.class);
            Join<PrestadorModel, LocalDate> data = b.join("diasBloqueados");
            bloqueado.select(b.get("id")).where(cb.equal(b.get("id"), root.get("id")), cb.equal(data, dia));

            return cb.and(cb.exists(naSemana), cb.not(cb.exists(bloqueado)));
        };
    }
}
