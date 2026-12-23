package br.fmu.projetoasthmaspace.Data.worker;

import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;


/** Refaz os alarmes quando o aparelho reinicia, o app é atualizado ou o alarme exato é liberado. */
public class BootReceiver extends BroadcastReceiver {

    private static final String TAG = "BootReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        String acao = intent.getAction();
        // Na atualização, recupera os lembretes que versões antigas deixaram sem alarme
        boolean refazerTodos = Intent.ACTION_BOOT_COMPLETED.equals(acao)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(acao);
        if (!refazerTodos && !AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED.equals(acao)) {
            return;
        }

        Log.d(TAG, "Reagendando alarmes — " + acao);

        NotificacaoScheduler.agendarProximoAlarme(context);
        LembreteScheduler.reagendarTodos(context, refazerTodos);
    }
}
