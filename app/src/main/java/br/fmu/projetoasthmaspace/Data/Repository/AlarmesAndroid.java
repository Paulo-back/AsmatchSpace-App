package br.fmu.projetoasthmaspace.Data.Repository;

import android.content.Context;
import android.util.Log;

import java.util.List;

import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteInstancia;
import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteTemplate;
import br.fmu.projetoasthmaspace.Core.Util.LembreteAgendado;
import br.fmu.projetoasthmaspace.Data.Local.NotificacaoDatabase;
import br.fmu.projetoasthmaspace.Data.worker.LembreteScheduler;

class AlarmesAndroid implements AlarmesDeLembrete {

    private static final String TAG = "Lembretes";

    private final Context context;

    AlarmesAndroid(Context context) {
        this.context = context.getApplicationContext();
    }

    @Override
    public void agendar(LembreteTemplate template) {
        try {
            if (!LembreteScheduler.agendar(context, LembreteAgendado.de(template), System.currentTimeMillis())) {
                Log.d(TAG, "Sem próximo disparo, não agendado — templateId=" + template.id);
            }
        } catch (Exception e) {
            Log.e(TAG, "Falha ao agendar templateId=" + template.id, e);
        }
    }

    @Override
    public void cancelar(long templateId) {
        LembreteScheduler.cancelar(context, templateId);
    }

    @Override
    public void pularDia(long templateId, String dia) {
        LembreteScheduler.pularDia(context, templateId, dia);
    }

    @Override
    public void limparHistorico(long templateId) {
        new Thread(() ->
                NotificacaoDatabase.getInstance(context).dao().deletarPorTemplate(templateId)
        ).start();
    }

    @Override
    public LembreteAgendado salvo(long templateId) {
        return LembreteScheduler.salvo(context, templateId);
    }

    @Override
    public List<LembreteAgendado> salvos() {
        return LembreteScheduler.salvos(context);
    }

    @Override
    public void migrarAntigos(List<LembreteInstancia> instancias) {
        LembreteScheduler.migrarRegistrosSemTemplate(context, instancias);
    }
}
