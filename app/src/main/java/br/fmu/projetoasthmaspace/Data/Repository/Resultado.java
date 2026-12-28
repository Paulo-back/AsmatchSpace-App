package br.fmu.projetoasthmaspace.Data.Repository;

/** Resposta de uma operação. A mensagem de erro já vem pronta para mostrar à pessoa. */
public interface Resultado<T> {
    void sucesso(T valor);

    void erro(String mensagem);
}
