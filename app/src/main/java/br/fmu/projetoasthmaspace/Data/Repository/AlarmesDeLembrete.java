package br.fmu.projetoasthmaspace.Data.Repository;

import java.util.List;

import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteInstancia;
import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteTemplate;
import br.fmu.projetoasthmaspace.Core.Util.LembreteAgendado;

/** O que fica no aparelho sobre cada lembrete: o alarme e o histórico de notificações. */
public interface AlarmesDeLembrete {

    void agendar(LembreteTemplate template);

    void cancelar(long templateId);

    /** Não toca no dia removido; os outros dias continuam. */
    void pularDia(long templateId, String dia);

    void limparHistorico(long templateId);

    /** O alarme guardado, ou null se não existir ou não puder ser lido. */
    LembreteAgendado salvo(long templateId);

    List<LembreteAgendado> salvos();

    /** Liga ao servidor os alarmes criados por versões antigas do app. */
    void migrarAntigos(List<LembreteInstancia> instancias);
}
