package br.fmu.projetoasthmaspace.Presentation.ViewModel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import br.fmu.projetoasthmaspace.Core.Domain.Diario.DiarioResponse;

/** Tudo o que a tela do Diário precisa para se desenhar. */
public final class EstadoDiario {

    /** Aguardando o começo da lista; as páginas seguintes chegam com a tela já visível. */
    public final boolean carregando;
    public final boolean editando;
    public final boolean salvandoEdicao;
    /** Se a janela de nova anotação deve estar na tela. */
    public final boolean novaAberta;
    public final boolean registrando;
    public final boolean baixandoPdf;
    /** Em meses. */
    public final int periodo;
    /** O dia mostrado como "Hoje" (yyyy-MM-dd). */
    public final String dia;
    public final List<DiarioResponse> hoje = new ArrayList<>();
    /** Por data, na ordem do servidor: do dia mais recente para o mais antigo. */
    public final Map<String, List<DiarioResponse>> anteriores = new LinkedHashMap<>();

    EstadoDiario(boolean carregando, boolean editando, boolean salvandoEdicao, boolean novaAberta, boolean registrando,
                 boolean baixandoPdf, int periodo, String dia, List<DiarioResponse> registros) {
        this.carregando = carregando;
        this.editando = editando;
        this.salvandoEdicao = salvandoEdicao;
        this.novaAberta = novaAberta;
        this.registrando = registrando;
        this.baixandoPdf = baixandoPdf;
        this.periodo = periodo;
        this.dia = dia;
        for (DiarioResponse r : registros) {
            if (dia.equals(r.getData())) hoje.add(r);
            else anteriores.computeIfAbsent(r.getData(), data -> new ArrayList<>()).add(r);
        }
    }
}
