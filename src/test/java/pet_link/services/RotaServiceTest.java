package pet_link.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import pet_link.dtos.PrestadorResponseDTO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Leitura da resposta da Matrix API do Mapbox (sem rede). */
class RotaServiceTest {

    private static PrestadorResponseDTO prestador(long id) {
        PrestadorResponseDTO dto = new PrestadorResponseDTO();
        dto.setId(id);
        dto.setDistanciaKm(2.0);
        return dto;
    }

    @Test
    void preencheMinutosEDistanciaPelaRua_eIgnoraQuemNaoTemRota() throws Exception {
        var resposta = new ObjectMapper().readTree("""
                {"code":"Ok","durations":[[0,754.2,null,20]],"distances":[[0,4321.0,null,150]]}""");
        var a = prestador(1);
        var semRota = prestador(2);
        var vizinho = prestador(3);

        var rotas = RotaService.preencher(resposta, List.of(a, semRota, vizinho), 0);

        assertThat(a.getTempoCarroMin()).isEqualTo(13);
        assertThat(a.getDistanciaKm()).isEqualTo(4.3);
        assertThat(semRota.getTempoCarroMin()).isNull();
        assertThat(semRota.getDistanciaKm()).isEqualTo(2.0);
        assertThat(vizinho.getTempoCarroMin()).isEqualTo(1);
        assertThat(rotas).containsOnlyKeys(1L, 3L);
    }

    @Test
    void respostaDeErroNaoMudaNada() throws Exception {
        var a = prestador(1);
        RotaService.preencher(new ObjectMapper().readTree("{\"code\":\"InvalidInput\"}"), List.of(a), 0);
        assertThat(a.getTempoCarroMin()).isNull();
        assertThat(a.getDistanciaKm()).isEqualTo(2.0);
    }
}
