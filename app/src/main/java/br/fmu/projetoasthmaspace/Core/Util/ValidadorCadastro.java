package br.fmu.projetoasthmaspace.Core.Util;

/** Regras do cadastro, iguais às do servidor. Os métodos devolvem a mensagem de erro, ou null se estiver certo. */
public final class ValidadorCadastro {

    private ValidadorCadastro() {
    }

    public static String erroNome(String nome) {
        return nome.trim().isEmpty() ? "Informe seu nome." : null;
    }

    public static String erroEmail(String email) {
        String limpo = email.trim();
        if (limpo.isEmpty()) return "Informe seu e-mail.";
        return limpo.matches("[^@\\s]+@[^@\\s.]+(\\.[^@\\s.]+)+") ? null : "E-mail inválido.";
    }

    /** Opcional, mas incompleto não vale. */
    public static String erroTelefone(String telefone) {
        int digitos = soDigitos(telefone).length();
        if (telefone.trim().isEmpty() || digitos == 10 || digitos == 11) return null;
        return "Informe o DDD e o número, com 10 ou 11 dígitos.";
    }

    /** Opcional, mas incompleto não vale. */
    public static String erroCpf(String cpf) {
        if (cpf.trim().isEmpty()) return null;
        String digitos = soDigitos(cpf);
        if (digitos.length() != 11) return "O CPF tem 11 dígitos.";
        boolean certo = !digitos.matches("(\\d)\\1{10}")
                && verificador(digitos, 9) == digitos.charAt(9) - '0'
                && verificador(digitos, 10) == digitos.charAt(10) - '0';
        return certo ? null : "CPF inválido. Confira os números.";
    }

    /** Dígito verificador calculado sobre os primeiros números do CPF. */
    private static int verificador(String digitos, int quantos) {
        int soma = 0;
        for (int i = 0; i < quantos; i++) soma += (digitos.charAt(i) - '0') * (quantos + 1 - i);
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }

    /** O servidor recusa parênteses, espaços e traços. */
    public static String soDigitos(String texto) {
        return texto.replaceAll("[^0-9]", "");
    }
}
