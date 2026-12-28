package br.fmu.projetoasthmaspace.Presentation.ViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteInstancia;

/** Tudo o que a tela de Lembretes precisa para se desenhar. */
public final class EstadoLembretes {

    public enum Filtro {TODOS, HOJE, PENDENTES, CONCLUIDOS}

    public final boolean carregando;
    /** Falso até a primeira resposta do servidor: a lista vazia ainda não quer dizer "nenhum lembrete". */
    public final boolean carregado;
    public final boolean editando;
    /** Se a janela de criar ou editar lembrete deve estar na tela. */
    public final boolean janelaAberta;
    public final boolean salvando;
    public final Filtro filtro;
    public final int periodo;

    public final int hoje;
    public final int pendentes;
    public final int todos;
    public final int concluidos;

    /** Lembretes do filtro atual por data (yyyy-MM-dd), da mais nova para a mais antiga. */
    public final SortedMap<String, List<LembreteInstancia>> dias;

    EstadoLembretes(boolean carregando, boolean carregado, boolean editando, boolean janelaAberta,
                    boolean salvando, Filtro filtro, int periodo, List<LembreteInstancia> lembretes, String dataDeHoje) {
        this.carregando = carregando;
        this.carregado = carregado;
        this.editando = editando;
        this.janelaAberta = janelaAberta;
        this.salvando = salvando;
        this.filtro = filtro;
        this.periodo = periodo;

        int hoje = 0, concluidos = 0;
        dias = new TreeMap<>(Collections.reverseOrder());
        for (LembreteInstancia l : lembretes) {
            if (l.data == null) continue;
            boolean ehHoje = l.data.equals(dataDeHoje);
            if (ehHoje) hoje++;
            if (l.isConcluido()) concluidos++;

            boolean mostrar = filtro == Filtro.TODOS
                    || filtro == Filtro.HOJE && ehHoje
                    || filtro == Filtro.PENDENTES && !l.isConcluido()
                    || filtro == Filtro.CONCLUIDOS && l.isConcluido();
            if (mostrar) dias.computeIfAbsent(l.data, d -> new ArrayList<>()).add(l);
        }
        for (List<LembreteInstancia> dia : dias.values()) dia.sort(Comparator.comparing(l -> l.horario));

        this.hoje = hoje;
        this.concluidos = concluidos;
        this.todos = lembretes.size();
        this.pendentes = todos - concluidos;
    }
}
