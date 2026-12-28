package br.fmu.projetoasthmaspace.Data.worker;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteInstancia;
import br.fmu.projetoasthmaspace.Core.Util.LembreteAgendado;
import br.fmu.projetoasthmaspace.Core.Util.PermissoesLembrete;
import br.fmu.projetoasthmaspace.Data.Local.NotificacaoDatabase;

/** Único lugar que agenda, cancela e guarda os alarmes de lembrete. */
public class LembreteScheduler {

    private static final String TAG = "LembreteScheduler";

    private static final String PREFIXO = "lembrete_";
    private static final String MIGRADO = "migrado_v2";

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

        prefs(context).edit().putString(proximo.chave(), proximo.gravar()).apply();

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
     * @param refazerTodos true quando os alarmes podem ter se perdido, como num reinício. Se for false,
     *                     um lembrete atrasado ainda está na fila do Android e não é tocado aqui.
     */
    public static void reagendarTodos(Context context, boolean refazerTodos) {
        SharedPreferences prefs = prefs(context);
        long agora = System.currentTimeMillis();

        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            if (!(entry.getValue() instanceof String)) continue; // ex.: migrado_v2

            LembreteAgendado lembrete = LembreteAgendado.ler((String) entry.getValue());
            if (lembrete == null) {
                Log.w(TAG, "Entrada inválida, ignorando: " + entry.getKey());
                continue;
            }
            if (!refazerTodos && lembrete.disparoEmMillis() < agora) continue;

            if (!agendar(context, lembrete, agora)) {
                prefs.edit().remove(entry.getKey()).apply();
                Log.d(TAG, "Lembrete encerrado removido: " + entry.getKey());
            }
        }
    }

    /** Não toca no dia removido pela pessoa; os outros dias continuam. */
    public static void pularDia(Context context, long templateId, String dia) {
        LembreteAgendado salvo = salvo(context, templateId);
        if (salvo == null || !salvo.data.equals(dia)) return; // o próximo alarme é de outro dia

        long agora = System.currentTimeMillis();
        LembreteAgendado seguinte = salvo.seguinte(agora);
        if (seguinte == null || !agendar(context, seguinte, agora)) {
            // Era o último dia. O registro fica: sem ele, o app reagendaria a partir do servidor
            cancelarAlarme(context, salvo.requestCode());
        }
    }

    /** Cancela o alarme e apaga o registro, senão ele voltaria no próximo reinício. */
    public static void cancelar(Context context, long templateId) {
        int requestCode = (int) templateId;
        cancelarAlarme(context, requestCode);
        prefs(context).edit().remove(LembreteAgendado.chave(requestCode)).apply();
        Log.d(TAG, "Alarme cancelado — requestCode=" + requestCode);
    }

    /** Cancela todos os alarmes de lembrete e limpa a persistência local.
     *  Chamar no logout — os lembretes pertencem à conta, não ao aparelho. */
    public static void cancelarTodos(Context context) {
        SharedPreferences.Editor editor = prefs(context).edit();

        for (String chave : prefs(context).getAll().keySet()) {
            if (!chave.startsWith(PREFIXO)) continue; // preserva flags como migrado_v2
            try {
                cancelarAlarme(context, Integer.parseInt(chave.substring(PREFIXO.length())));
            } catch (NumberFormatException e) {
                Log.w(TAG, "Chave corrompida removida: " + chave);
            }
            editor.remove(chave);
        }
        editor.apply();

        // Histórico local pertence à conta que saiu — não deve vazar para a próxima
        new Thread(() ->
                NotificacaoDatabase.getInstance(context).dao().deletarTodas()
        ).start();
    }

    /** Verdadeiro mesmo se o registro estiver ilegível: o alarme ainda é de um lembrete válido. */
    public static boolean temRegistro(Context context, int requestCode) {
        return prefs(context).contains(LembreteAgendado.chave(requestCode));
    }

    /** O lembrete guardado, ou null se não existir ou não puder ser lido. */
    public static LembreteAgendado salvo(Context context, long templateId) {
        return LembreteAgendado.ler(
                prefs(context).getString(LembreteAgendado.chave((int) templateId), null));
    }

    public static List<LembreteAgendado> salvos(Context context) {
        List<LembreteAgendado> lista = new ArrayList<>();
        for (Object valor : prefs(context).getAll().values()) {
            LembreteAgendado lembrete = valor instanceof String
                    ? LembreteAgendado.ler((String) valor) : null;
            if (lembrete != null) lista.add(lembrete);
        }
        return lista;
    }

    /** Roda uma vez: liga ao template os registros de antes do templateId, que tinham seis campos. */
    public static void migrarRegistrosSemTemplate(Context context, List<LembreteInstancia> instancias) {
        SharedPreferences prefs = prefs(context);
        if (prefs.getBoolean(MIGRADO, false)) return;

        SharedPreferences.Editor editor = prefs.edit();
        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            if (!(entry.getValue() instanceof String)) continue;
            String valor = (String) entry.getValue();
            String[] partes = valor.split("\\|");
            if (LembreteAgendado.ler(valor) != null || partes.length != 6) continue;

            editor.remove(entry.getKey()); // chave antiga, calculada por hash
            Long templateId = templateDoRegistro(partes, instancias);
            LembreteAgendado lembrete = templateId == null ? null
                    : LembreteAgendado.ler(valor + "|" + templateId);
            if (lembrete != null) editor.putString(lembrete.chave(), lembrete.gravar());
            Log.d(TAG, "Registro antigo " + (lembrete == null ? "removido" : "migrado"));
        }
        editor.putBoolean(MIGRADO, true).apply();

        reagendarTodos(context, true);
    }

    private static Long templateDoRegistro(String[] partes, List<LembreteInstancia> instancias) {
        try {
            String horario = String.format(Locale.US, "%02d:%02d",
                    Integer.parseInt(partes[2]), Integer.parseInt(partes[3]));
            for (LembreteInstancia inst : instancias) {
                if (partes[0].equals(inst.titulo)
                        && inst.horario != null && inst.horario.startsWith(horario)) {
                    return inst.templateId;
                }
            }
        } catch (NumberFormatException ignored) {
            // Registro corrompido: tratado como sem correspondência
        }
        return null;
    }

    private static void cancelarAlarme(Context context, int requestCode) {
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, requestCode, new Intent(context, LembreteReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) alarmManager.cancel(pendingIntent);
        pendingIntent.cancel();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("lembretes_reboot", Context.MODE_PRIVATE);
    }
}
