package br.fmu.projetoasthmaspace.Core.Util;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

import java.util.Map;

import br.fmu.projetoasthmaspace.Data.Local.NotificacaoDatabase;
import br.fmu.projetoasthmaspace.Data.worker.LembreteReceiver;

public class AlarmeLembreteUtil {

    private static final String TAG = "AlarmeLembreteUtil";

    private static final String PREFS = "lembretes_reboot";

    /**
     * Agenda o próximo disparo e guarda o lembrete para sobreviver a uma reinicialização.
     * Devolve false, sem agendar, quando não há próximo disparo.
     */
    public static boolean agendar(Context context, LembreteAgendado lembrete, long agora) {
        LembreteAgendado proximo = lembrete.proximo(agora);
        if (proximo == null) return false;

        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return false;

        Intent intent = new Intent(context, LembreteReceiver.class);
        intent.putExtra("titulo", proximo.titulo);
        intent.putExtra("mensagem", proximo.mensagem);
        intent.putExtra("hora", proximo.hora);
        intent.putExtra("minuto", proximo.minuto);
        intent.putExtra("recorrencia", proximo.recorrencia);
        intent.putExtra("requestCode", proximo.requestCode());
        intent.putExtra("templateId", proximo.templateId);
        intent.putExtra("dataFim", proximo.dataFim);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, proximo.requestCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(proximo.chave(), proximo.gravar()).apply();

        long quando = proximo.disparoEmMillis();
        // As duas formas tocam com o aparelho em repouso; sem a permissão, o horário é aproximado
        if (PermissoesLembrete.alarmeExatoLiberado(context)) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pendingIntent);
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pendingIntent);
        }
        Log.d(TAG, "Agendado (" + proximo.recorrencia + ") para " + proximo.data + " "
                + proximo.hora + ":" + proximo.minuto + " requestCode=" + proximo.requestCode());
        return true;
    }

    /**
     * Agenda de novo os lembretes guardados.
     *
     * @param aposReinicio true quando o aparelho reiniciou e os alarmes se perderam. Se for false,
     *                     um lembrete atrasado ainda está na fila do Android e não é tocado aqui.
     */
    public static void reagendarTodos(Context context, boolean aposReinicio) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long agora = System.currentTimeMillis();

        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            if (!(entry.getValue() instanceof String)) continue; // ex.: migrado_v2

            LembreteAgendado lembrete = LembreteAgendado.ler((String) entry.getValue());
            if (lembrete == null) {
                Log.w(TAG, "Entrada inválida, ignorando: " + entry.getKey());
                continue;
            }
            if (!aposReinicio && lembrete.disparoEmMillis() < agora) continue;

            if (!agendar(context, lembrete, agora)) {
                prefs.edit().remove(entry.getKey()).apply();
                Log.d(TAG, "Lembrete encerrado removido: " + entry.getKey());
            }
        }
    }

    /** Cancela todos os alarmes de lembrete e limpa a persistência local.
     *  Chamar no logout — os lembretes pertencem à conta, não ao aparelho. */
    public static void cancelarTodos(Context context) {
        SharedPreferences prefs = context
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        SharedPreferences.Editor editor = prefs.edit();

        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith("lembrete_")) continue; // preserva flags como migrado_v2

            try {
                int requestCode = Integer.parseInt(key.substring("lembrete_".length()));
                Intent intent = new Intent(context, LembreteReceiver.class);
                PendingIntent pi = PendingIntent.getBroadcast(
                        context, requestCode, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                if (alarmManager != null) alarmManager.cancel(pi);
                pi.cancel();
                editor.remove(key);
                Log.d(TAG, "Cancelado no logout — " + key);
            } catch (NumberFormatException e) {
                editor.remove(key); // entrada corrompida: remove mesmo assim
            }
        }
        editor.apply();

        // Histórico local pertence à conta que saiu — não deve vazar para a próxima
        new Thread(() ->
                NotificacaoDatabase.getInstance(context).dao().deletarTodas()
        ).start();
    }
}