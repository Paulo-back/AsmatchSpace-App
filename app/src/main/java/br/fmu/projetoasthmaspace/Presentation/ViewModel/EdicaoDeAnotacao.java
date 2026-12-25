package br.fmu.projetoasthmaspace.Presentation.ViewModel;

/** O que está nos campos de uma anotação em edição. */
public final class EdicaoDeAnotacao {

    final long id;
    public final String titulo;
    public final String intensidade;
    public final String descricao;

    /** @param intensidade null se nenhuma estiver escolhida, como nos registros antigos */
    public EdicaoDeAnotacao(long id, String titulo, String intensidade, String descricao) {
        this.id = id;
        this.titulo = titulo;
        this.intensidade = intensidade;
        this.descricao = descricao;
    }

    EdicaoDeAnotacao semSobras() {
        return new EdicaoDeAnotacao(id, titulo.trim(), intensidade, descricao.trim());
    }
}
