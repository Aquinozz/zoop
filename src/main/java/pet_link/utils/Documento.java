package pet_link.utils;

/** Confere CPF e CNPJ pelos dígitos verificadores (não diz se o documento existe, só se foi digitado certo). */
public final class Documento {

    private Documento() {
    }

    public static String soDigitos(String texto) {
        return texto == null ? "" : texto.replaceAll("\\D", "");
    }

    public static boolean cpfValido(String cpf) {
        String d = soDigitos(cpf);
        if (d.length() != 11 || d.chars().distinct().count() == 1) return false;
        return digito(d, 9, 10) == d.charAt(9) - '0' && digito(d, 10, 11) == d.charAt(10) - '0';
    }

    public static boolean cnpjValido(String cnpj) {
        String d = soDigitos(cnpj);
        if (d.length() != 14 || d.chars().distinct().count() == 1) return false;
        return digitoCnpj(d, 12) == d.charAt(12) - '0' && digitoCnpj(d, 13) == d.charAt(13) - '0';
    }

    /** CPF: pesos decrescentes a partir de `pesoInicial` sobre os `n` primeiros dígitos. */
    private static int digito(String d, int n, int pesoInicial) {
        int soma = 0;
        for (int i = 0; i < n; i++) soma += (d.charAt(i) - '0') * (pesoInicial - i);
        int resto = soma * 10 % 11;
        return resto == 10 ? 0 : resto;
    }

    /** CNPJ: pesos 2..9 repetidos da direita para a esquerda sobre os `n` primeiros dígitos. */
    private static int digitoCnpj(String d, int n) {
        int soma = 0;
        for (int i = 0; i < n; i++) soma += (d.charAt(n - 1 - i) - '0') * (2 + i % 8);
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }
}
