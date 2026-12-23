package br.fmu.projetoasthmaspace.Data.worker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

public class QualidadeArReceiver extends BroadcastReceiver {

    private static final String TAG = "QualidadeArReceiver";

    // Não chamar agendarProximoAlarme aqui — o reagendamento é
    // responsabilidade do QualidadeArWorker ao final do doWork()

    @Override
    public void onReceive(Context context, Intent intent) {
        Log.d(TAG, "Alarme recebido — iniciando Worker");

        OneTimeWorkRequest workRequest = new OneTimeWorkRequest.Builder(QualidadeArWorker.class)
                .build();
        WorkManager.getInstance(context)
                .enqueueUniqueWork(
                        NotificacaoScheduler.TRABALHO,
                        ExistingWorkPolicy.KEEP,
                        workRequest
                );

    }
}