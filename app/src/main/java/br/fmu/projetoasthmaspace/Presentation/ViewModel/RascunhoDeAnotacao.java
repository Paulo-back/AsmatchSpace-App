package br.fmu.projetoasthmaspace.Presentation.ViewModel;

/** O que está na janela de nova anotação. */
public final class RascunhoDeAnotacao {

    public String titulo = "";
    /** null até a pessoa escolher. */
    public String intensidade;
    public String descricao = "";

    /** Horário da primeira tentativa: ao repetir, o servidor reconhece o mesmo registro. */
    Long momento;

    RascunhoDeAnotacao() {
    }

    boolean completo() {
        return !titulo.trim().isEmpty() && intensidade != null && !descricao.trim().isEmpty();
    }
}
