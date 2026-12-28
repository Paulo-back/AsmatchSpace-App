package br.fmu.projetoasthmaspace.Data.worker;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.work.WorkManager;

import br.fmu.projetoasthmaspace.Core.Util.JanelaQualidadeAr;

public class NotificacaoScheduler {

    private static final String TAG = "NotificacaoScheduler";

    static final String TRABALHO = "qualidade_ar_check";

    /** Tarefa a cada 3 h da versão 3.0: continua viva depois da atualização e duplica os avisos. */
    private static final String TRABALHO_ANTIGO = "qualidade_ar_worker";

    /** Falso quando a pessoa desativou os avisos nas Configurações. */
    public static boolean ativas(Context context) {
        return context.getSharedPreferences("CONFIG", Context.MODE_PRIVATE)
                .getBoolean("notificacoes_ativas", true);
    }

    /**
     * Chamado uma vez no Application.onCreate para garantir que
     * sempre existe um alarme agendado ao iniciar o processo do app.
     */
    public static void agendarVerificacaoAr(Context context) {
        WorkManager.getInstance(context).cancelUniqueWork(TRABALHO_ANTIGO);
        agendarProximoAlarme(context);
    }

    /**
     * Agenda o próximo alarme da sequência (janelas fixas de 7h às 22h).
     * Chamado pelo QualidadeArWorker ao final de doWork() — nunca pelo
     * QualidadeArReceiver — para que o próximo disparo seja calculado
     * apenas após a conclusão da verificação atual.
     * Com os avisos desativados, cancela em vez de agendar.
     */
    public static void agendarProximoAlarme(Context context) {
        if (!ativas(context)) {
            cancelar(context);
            return;
        }
        long proximoDisparo = JanelaQualidadeAr.proxima(System.currentTimeMillis());

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pendingIntent = criarPendingIntent(context);

        if (alarmManager == null) return;

        // Android 12+: verifica se pode agendar alarmes exatos
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (!alarmManager.canScheduleExactAlarms()) {
                Log.w(TAG, "Sem permissão para alarmes exatos. Usando inexato.");
                alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        proximoDisparo,
                        pendingIntent
                );
                return;
            }
        }

        // Alarme exato — funciona mesmo em Doze Mode
        alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                proximoDisparo,
                pendingIntent
        );

        Log.d(TAG, "Próximo alarme agendado para: " + new java.util.Date(proximoDisparo));
    }

    /** Cancela o próximo alarme e a verificação em andamento. */
    public static void cancelar(Context context) {
        WorkManager.getInstance(context).cancelUniqueWork(TRABALHO);
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            alarmManager.cancel(criarPendingIntent(context));
            Log.d(TAG, "Alarmes cancelados.");
        }
    }

    private static PendingIntent criarPendingIntent(Context context) {
        Intent intent = new Intent(context, QualidadeArReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getBroadcast(context, 0, intent, flags);
    }
}
