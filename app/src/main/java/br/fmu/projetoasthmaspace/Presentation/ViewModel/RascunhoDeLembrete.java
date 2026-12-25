package br.fmu.projetoasthmaspace.Presentation.ViewModel;

import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteTemplate;
import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteTemplateRequest;
import br.fmu.projetoasthmaspace.Core.Util.LembreteAgendado;

/** O que está na janela de lembrete, com as regras para salvar. */
public final class RascunhoDeLembrete {

    public static final String NENHUMA = "NENHUMA";
    public static final String DIARIA = "DIARIA";
    public static final String SEMANAL = "SEMANAL";

    /** O lembrete em edição, ou null se for um novo. */
    private final LembreteTemplate original;

    public String titulo = "";
    /** HH:mm, ou null até a pessoa escolher. */
    public String horario;
    /** yyyy-MM-dd, ou null para começar hoje. */
    public String dataInicio;
    /** yyyy-MM-dd, ou null se não termina. */
    public String dataFim;
    public String recorrencia = NENHUMA;
    /** De 1 (segunda) a 7 (domingo). */
    public final Set<Integer> dias = new TreeSet<>();

    /** Lembrete novo. */
    RascunhoDeLembrete() {
        original = null;
    }

    /** Edição de um lembrete que já existe. */
    RascunhoDeLembrete(LembreteTemplate original) {
        this.original = original;
        if (original.titulo != null) titulo = original.titulo;
        if (original.horario != null) horario = original.getHorarioFormatado();
        dataInicio = original.dataInicio;
        dataFim = original.dataFim;
        if (original.tipoRecorrencia != null) recorrencia = original.tipoRecorrencia;
        for (int dia = 1; dia <= 7; dia++) {
            if (original.diasSemana != null && original.diasSemana.contains(String.valueOf(dia))) dias.add(dia);
        }
    }

    public boolean editando() {
        return original != null;
    }

    long id() {
        return original.id;
    }

    /** O que falta corrigir, ou null se puder salvar. */
    String erro(String hoje) {
        if (titulo.trim().isEmpty()) return "Informe o título.";
        if (horario == null) return "Selecione o horário.";
        if (recorrencia.equals(SEMANAL) && dias.isEmpty()) return "Selecione ao menos um dia.";
        // Um lembrete antigo com datas erradas ainda pode ter o título ou o horário editado
        if (!mesmasDatas() && LembreteAgendado.terminaAntesDeComecar(inicio(hoje), fim())) {
            return "A data final não pode ser antes do início.";
        }
        return null;
    }

    private boolean mesmasDatas() {
        return editando() && dataInicio != null && dataInicio.equals(original.dataInicio)
                && fim() != null && fim().equals(original.dataFim);
    }

    LembreteTemplateRequest pedido(String hoje) {
        LembreteTemplateRequest pedido = new LembreteTemplateRequest(titulo.trim(), horario + ":00",
                inicio(hoje), fim(), recorrencia, recorrencia.equals(SEMANAL) ? diasSeparados() : null);
        if (editando() && original.dataFim != null && pedido.dataFim == null) pedido.removerDataFim = true;
        return pedido;
    }

    private String inicio(String hoje) {
        return dataInicio != null ? dataInicio : hoje;
    }

    /** Sem repetição não há data final. */
    private String fim() {
        return recorrencia.equals(NENHUMA) ? null : dataFim;
    }

    private String diasSeparados() {
        StringBuilder s = new StringBuilder();
        for (int dia : dias) s.append(s.length() == 0 ? "" : ",").append(dia);
        return s.toString();
    }

    public static String horario(int hora, int minuto) {
        return String.format(Locale.US, "%02d:%02d", hora, minuto);
    }
}
