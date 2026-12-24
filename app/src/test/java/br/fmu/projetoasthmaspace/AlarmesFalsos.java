package br.fmu.projetoasthmaspace;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteInstancia;
import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteTemplate;
import br.fmu.projetoasthmaspace.Core.Util.LembreteAgendado;
import br.fmu.projetoasthmaspace.Data.Repository.AlarmesDeLembrete;

/** Alarmes em memória, e os lembretes que tiveram o dia pulado ou o histórico apagado. */
class AlarmesFalsos implements AlarmesDeLembrete {

    final Map<Long, LembreteAgendado> agendados = new TreeMap<>();
    final List<String> pulados = new ArrayList<>();
    final List<Long> historicoApagado = new ArrayList<>();

    @Override
    public void agendar(LembreteTemplate template) {
        agendados.put(template.id, LembreteAgendado.de(template));
    }

    @Override
    public void cancelar(long templateId) {
        agendados.remove(templateId);
    }

    @Override
    public void pularDia(long templateId, String dia) {
        pulados.add(templateId + " " + dia);
    }

    @Override
    public void limparHistorico(long templateId) {
        historicoApagado.add(templateId);
    }

    @Override
    public LembreteAgendado salvo(long templateId) {
        return agendados.get(templateId);
    }

    @Override
    public List<LembreteAgendado> salvos() {
        return new ArrayList<>(agendados.values());
    }

    @Override
    public void migrarAntigos(List<LembreteInstancia> instancias) {
    }
}
