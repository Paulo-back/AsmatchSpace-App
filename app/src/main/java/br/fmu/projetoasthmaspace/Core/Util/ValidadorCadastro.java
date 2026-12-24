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
        return cpf.trim().isEmpty() || soDigitos(cpf).length() == 11 ? null : "O CPF tem 11 dígitos.";
    }

    /** O servidor recusa parênteses, espaços e traços. */
    public static String soDigitos(String texto) {
        return texto.replaceAll("[^0-9]", "");
    }
}
