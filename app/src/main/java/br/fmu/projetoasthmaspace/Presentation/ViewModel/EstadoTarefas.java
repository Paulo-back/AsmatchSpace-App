package br.fmu.projetoasthmaspace.Presentation.ViewModel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteInstancia;

/** Tudo o que a tela de Tarefas precisa para se desenhar. */
public final class EstadoTarefas {

    public final boolean carregando;
    /** Em ordem de horário, como as concluídas. */
    public final List<LembreteInstancia> pendentes = new ArrayList<>();
    public final List<LembreteInstancia> concluidas = new ArrayList<>();
    /** O texto logo abaixo do título. */
    public final String resumo;

    /** @param tarefas as de hoje, ou null se ainda não foi possível carregar */
    EstadoTarefas(boolean carregando, List<LembreteInstancia> tarefas) {
        this.carregando = carregando;
        if (tarefas != null) {
            for (LembreteInstancia t : tarefas) (t.isConcluido() ? concluidas : pendentes).add(t);
        }
        Comparator<LembreteInstancia> porHorario = Comparator
                .comparing((LembreteInstancia t) -> t.horario).thenComparing(t -> t.instanciaId);
        pendentes.sort(porHorario);
        concluidas.sort(porHorario);
        resumo = resumo(tarefas);
    }

    private String resumo(List<LembreteInstancia> tarefas) {
        if (tarefas == null) return carregando ? "" : "Não foi possível carregar as tarefas.";
        if (tarefas.isEmpty()) return "Nenhuma tarefa para hoje.";
        return pendentes.size() == 1 ? "1 tarefa pendente" : pendentes.size() + " tarefas pendentes";
    }
}
