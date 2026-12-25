package br.fmu.projetoasthmaspace.Presentation.ViewModel;

/** O que está nos campos de uma anotação em edição. */
public final class EdicaoDeAnotacao {

    final long id;
    final String titulo;
    final String intensidade;
    final String descricao;

    /** @param intensidade null se nenhuma estiver escolhida, como nos registros antigos */
    public EdicaoDeAnotacao(long id, String titulo, String intensidade, String descricao) {
        this.id = id;
        this.titulo = titulo;
        this.intensidade = intensidade;
        this.descricao = descricao;
    }
}
