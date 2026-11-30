package pet_link.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentoTest {

    @Test
    void confereOsDigitosDoCpf() {
        assertTrue(Documento.cpfValido("529.982.247-25"));
        assertTrue(Documento.cpfValido("11144477735"));
        assertFalse(Documento.cpfValido("529.982.247-24"));
        assertFalse(Documento.cpfValido("111.111.111-11"));
        assertFalse(Documento.cpfValido("123"));
        assertFalse(Documento.cpfValido(null));
    }

    @Test
    void confereOsDigitosDoCnpj() {
        assertTrue(Documento.cnpjValido("11.222.333/0001-81"));
        assertTrue(Documento.cnpjValido("00000000000191"));
        assertFalse(Documento.cnpjValido("11.222.333/0001-80"));
        assertFalse(Documento.cnpjValido("11111111111111"));
        assertFalse(Documento.cnpjValido("1122233300018"));
    }
}
