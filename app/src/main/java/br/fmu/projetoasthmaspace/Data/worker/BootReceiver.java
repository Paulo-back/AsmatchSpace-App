package br.fmu.projetoasthmaspace.Data.worker;

import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import br.fmu.projetoasthmaspace.Core.Util.AlarmeLembreteUtil;

/** Refaz os alarmes quando o aparelho reinicia ou quando o alarme exato é liberado. */
public class BootReceiver extends BroadcastReceiver {

    private static final String TAG = "BootReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        String acao = intent.getAction();
        boolean reiniciou = Intent.ACTION_BOOT_COMPLETED.equals(acao);
        if (!reiniciou && !AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED.equals(acao)) {
            return;
        }

        Log.d(TAG, reiniciou ? "Boot detectado — reagendando alarmes."
                : "Alarme exato liberado — reagendando alarmes.");

        NotificacaoScheduler.agendarProximoAlarme(context);
        AlarmeLembreteUtil.reagendarTodos(context, reiniciou);
    }
}
