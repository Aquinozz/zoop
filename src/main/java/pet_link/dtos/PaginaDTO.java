package pet_link.dtos;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/** Resposta paginada padrão da API. */
public record PaginaDTO<T>(List<T> itens, int pagina, int tamanho, long total, int totalPaginas) {

    public static <E, T> PaginaDTO<T> de(Page<E> page, Function<E, T> conversor) {
        return new PaginaDTO<>(
                page.getContent().stream().map(conversor).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
