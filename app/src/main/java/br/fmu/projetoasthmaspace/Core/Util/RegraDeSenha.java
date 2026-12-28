package br.fmu.projetoasthmaspace.Core.Util;

/** Regra de senha nova, igual à do servidor. Não vale para o login: senhas antigas continuam aceitas. */
public final class RegraDeSenha {

    public static final int MINIMO = 8;
    public static final String MENSAGEM = "Mínimo " + MINIMO + " caracteres";

    private RegraDeSenha() {
    }

    public static boolean curta(String senha) {
        return senha.length() < MINIMO;
    }
}
