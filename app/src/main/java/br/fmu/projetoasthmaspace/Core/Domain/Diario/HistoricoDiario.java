package br.fmu.projetoasthmaspace.Core.Domain.Diario;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Registros do diário já baixados, do mais recente para o mais antigo. Não depende do Android. */
public class HistoricoDiario {

    public static final int TAMANHO_PAGINA = 50;

    private final Map<Long, DiarioResponse> registros = new LinkedHashMap<>();
    private boolean completo = false;

    /** Calculada pelo total, para reler a página certa depois de uma exclusão. */
    public int proximaPagina() {
        return registros.size() / TAMANHO_PAGINA;
    }

    public void adicionar(List<DiarioResponse> pagina, boolean ultima) {
        int antes = registros.size();
        for (DiarioResponse r : pagina) registros.put(r.getId(), r);
        // Página sem nada novo também encerra, para não pedir a mesma para sempre
        completo = ultima || registros.size() == antes;
    }

    /** O registro com este id, ou null. */
    public DiarioResponse buscar(Long id) {
        return registros.get(id);
    }

    /** Troca um registro já baixado, sem mudar a posição dele. */
    public void atualizar(DiarioResponse novo) {
        registros.replace(novo.getId(), novo);
    }

    public void remover(Long id) {
        registros.remove(id);
    }

    /** Verdadeiro se ainda pode haver no servidor registros a partir da data (yyyy-MM-dd). */
    public boolean faltaCarregar(String desde) {
        if (completo) return false;
        String maisAntiga = null;
        for (DiarioResponse r : registros.values()) maisAntiga = r.getData();
        return maisAntiga == null || maisAntiga.compareTo(desde) >= 0;
    }

    public List<DiarioResponse> desde(String data) {
        List<DiarioResponse> periodo = new ArrayList<>();
        for (DiarioResponse r : registros.values())
            if (r.getData() != null && r.getData().compareTo(data) >= 0) periodo.add(r);
        return periodo;
    }
}
